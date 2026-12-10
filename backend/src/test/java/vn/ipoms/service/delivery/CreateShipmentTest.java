package vn.ipoms.service.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import vn.ipoms.dto.request.delivery.CreateShipmentRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.delivery.DeliveryRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.delivery.impl.DeliveryServiceImpl;
import vn.ipoms.service.finance.impl.PrepaymentAllocationServiceImpl;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.warranty.WarrantyTicketService;

/**
 * UC-CS-08 Record On Delivering (DR-13, GBR-AC-03): pair counts per line, remaining pairs, order status, first
 * delivery freezing the debt start and payment term. The prepayment service is the real one so the first-delivery
 * rule is exercised end to end; repositories are in-memory stand-ins.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CreateShipmentTest {
    private static final long CS_USER = 9L;
    private static final long ORDER_ID = 100L;

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private WarrantyTicketService warrantyTicketService;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private PaymentRequestRepository paymentRequestRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private JobLensRepository jobLensRepository;

    private DeliveryServiceImpl service;
    private RxOrder order;
    private OrderItem item;
    /** Pairs of each order line in deliveries that are on the way or delivered. */
    private final Map<Long, Long> sentPairs = new HashMap<>();
    private final List<DeliveryItem> savedItems = new ArrayList<>();

    @BeforeEach
    void setUp() {
        var prepayment = new PrepaymentAllocationServiceImpl(
                rxOrderRepository, paymentRequestRepository, paymentAllocationRepository, systemParameterRepository);
        service = new DeliveryServiceImpl(deliveryRepository, deliveryItemRepository, orderItemRepository,
                userRepository, codeGeneratorService, orderStateMachineService, warrantyTicketService, prepayment,
                rxOrderRepository, warrantyTicketRepository, attachmentRepository, fileStorageService, jobLensRepository);

        Dealer dealer = Dealer.builder().id(7L).paymentTermDays(45).build();
        order = RxOrder.builder().id(ORDER_ID).orderCode("RX-100").dealer(dealer)
                .totalAmount(BigDecimal.valueOf(1_000_000)).build();
        setStatus(OrderStatusCode.READY_TO_DELIVERY);
        item = OrderItem.builder().id(1L).rxOrder(order).quantity(3).build();

        when(orderItemRepository.findById(1L)).thenReturn(Optional.of(item));
        // Both eyes of line 1 packed on the active job (DR-13).
        when(jobLensRepository.findByProductionJobOrderItemId(1L)).thenReturn(List.of(
                lens(activeJob, LensStatus.READY_TO_DELIVERY), lens(activeJob, LensStatus.READY_TO_DELIVERY)));
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(rxOrderRepository.findByIdForFinanceUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(codeGeneratorService.generateShipmentNo()).thenReturn("SH-2611-001");
        when(deliveryRepository.save(any(Delivery.class))).thenAnswer(call -> {
            Delivery delivery = call.getArgument(0);
            delivery.setId(500L + savedItems.size());
            return delivery;
        });
        when(deliveryItemRepository.save(any(DeliveryItem.class))).thenAnswer(call -> {
            DeliveryItem row = call.getArgument(0);
            savedItems.add(row);
            sentPairs.merge(row.getOrderItem().getId(), (long) row.getPairQty(), Long::sum);
            return row;
        });
        when(deliveryItemRepository.sumPairQtyByOrderItemIdAndDeliveryStatusIn(anyLong(), any()))
                .thenAnswer(call -> sentPairs.getOrDefault(call.<Long>getArgument(0), 0L));
        when(orderStateMachineService.transition(eq(ORDER_ID), eq(OrderStatusCode.ON_DELIVERING), anyString(), eq(CS_USER)))
                .thenAnswer(call -> {
                    setStatus(OrderStatusCode.ON_DELIVERING);
                    return null;
                });
    }

    @Test
    void partOfTheOrderThenTheRestThenNothingLeft() {
        service.createShipment(lines(2), "SHIPPER", null, null, CS_USER);
        assertThat(savedItems).singleElement().satisfies(row -> assertThat(row.getPairQty()).isEqualTo(2));

        service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);
        assertThat(savedItems).extracting(DeliveryItem::getPairQty).containsExactly(2, 1);

        assertThatThrownBy(() -> service.createShipment(lines(1), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
    }

    @Test
    void moreThanTheRemainingPairsIsBlocked() {
        sentPairs.put(1L, 2L);

        assertThatThrownBy(() -> service.createShipment(lines(2), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    void pairCountBelowOneIsRejected() {
        assertThatThrownBy(() -> service.createShipment(lines(0), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
    }

    @Test
    void orderInAnotherStatusIsBlockedAndNothingIsSaved() {
        for (OrderStatusCode status : List.of(OrderStatusCode.PENDING, OrderStatusCode.IN_PROCESS,
                OrderStatusCode.SUCCESS_DELIVERY, OrderStatusCode.CANCELLED)) {
            setStatus(status);
            assertThatThrownBy(() -> service.createShipment(lines(1), "SHIPPER", null, null, CS_USER))
                    .isInstanceOfSatisfying(AppException.class,
                            error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        }
        verify(deliveryRepository, never()).save(any());
        verify(codeGeneratorService, never()).generateShipmentNo();
    }

    @Test
    void failedDeliveryCanBeSentAgain() {
        // The failed delivery's pairs are not counted by the query (only ON_DELIVERING / SUCCESS).
        setStatus(OrderStatusCode.FAIL_DELIVERY);

        service.createShipment(lines(3), "SHIPPER", null, null, CS_USER);

        assertThat(savedItems).singleElement().satisfies(row -> assertThat(row.getPairQty()).isEqualTo(3));
        verify(orderStateMachineService).transition(eq(ORDER_ID), eq(OrderStatusCode.ON_DELIVERING), anyString(), eq(CS_USER));
        verify(deliveryItemRepository).sumPairQtyByOrderItemIdAndDeliveryStatusIn(
                1L, List.of(DeliveryStatus.ON_DELIVERING, DeliveryStatus.SUCCESS));
    }

    @Test
    void firstDeliveryFreezesDeliveryTimeAndTermLaterDeliveriesKeepThem() {
        LocalDateTime before = LocalDateTime.now().minusMinutes(1);
        service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);
        LocalDateTime firstDelivery = order.getDeliveredDate();
        assertThat(firstDelivery).isAfter(before);
        assertThat(order.getPaymentTermDays()).isEqualTo(45);

        order.getDealer().setPaymentTermDays(60);
        service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);

        assertThat(order.getDeliveredDate()).isEqualTo(firstDelivery);
        assertThat(order.getPaymentTermDays()).isEqualTo(45);
        // Already On Delivering: no second status change.
        verify(orderStateMachineService).transition(eq(ORDER_ID), eq(OrderStatusCode.ON_DELIVERING), anyString(), eq(CS_USER));
    }

    @Test
    void dealerWithoutTermGetsTheDefaultTerm() {
        order.getDealer().setPaymentTermDays(null);

        service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);

        assertThat(order.getPaymentTermDays()).isEqualTo(30);
    }

    @Test
    void legacyLineWithoutPairCountShipsAllRemainingPairs() {
        sentPairs.put(1L, 1L);

        service.createShipment(List.of(new CreateShipmentRequest.Item(1L, null)), "SHIPPER", null, null, CS_USER);

        assertThat(savedItems).singleElement().satisfies(row -> assertThat(row.getPairQty()).isEqualTo(2));
    }

    @Test
    void createdByIsTheSignedInUserAndMissingUserIsRejected() {
        assertThatThrownBy(() -> service.createShipment(lines(1), "SHIPPER", null, null, null))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
        verify(deliveryRepository, never()).save(any());

        Delivery delivery = service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);
        assertThat(delivery.getCreatedBy()).isEqualTo(CS_USER);
    }

    @Test
    void linesOfAnotherOrderOrRepeatedLinesAreRejected() {
        RxOrder other = RxOrder.builder().id(200L).build();
        when(orderItemRepository.findById(2L))
                .thenReturn(Optional.of(OrderItem.builder().id(2L).rxOrder(other).quantity(1).build()));

        assertThatThrownBy(() -> service.createShipment(List.of(new CreateShipmentRequest.Item(1L, 1),
                new CreateShipmentRequest.Item(2L, 1)), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
        assertThatThrownBy(() -> service.createShipment(List.of(new CreateShipmentRequest.Item(1L, 1),
                new CreateShipmentRequest.Item(1L, 1)), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    void cancelledLineIsRejectedEvenWhenTheOrderIsReadyToDelivery() {
        // UC-LL-08 REJECTED: both lenses cancelled, the job becomes inactive.
        ProductionJob stopped = ProductionJob.builder().id(31L).jobActive(false).build();
        when(jobLensRepository.findByProductionJobOrderItemId(1L)).thenReturn(List.of(
                lens(stopped, LensStatus.CANCELLED), lens(stopped, LensStatus.CANCELLED)));

        assertThatThrownBy(() -> service.createShipment(lines(1), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    void onDeliveringOrderNeedsTheLineLensesReadyOrDelivered() {
        setStatus(OrderStatusCode.ON_DELIVERING);
        when(jobLensRepository.findByProductionJobOrderItemId(1L)).thenReturn(List.of(
                lens(activeJob, LensStatus.READY_TO_DELIVERY, 1L), lens(activeJob, LensStatus.WAITING_QC2, 2L)));

        assertThatThrownBy(() -> service.createShipment(lines(1), "SHIPPER", null, null, CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));

        // Each eye counts its latest attempt: the right eye's old REMADE lens is replaced by the remake job's lens.
        ProductionJob old = ProductionJob.builder().id(30L).attemptNo(1).jobActive(false).build();
        ProductionJob remake = ProductionJob.builder().id(32L).attemptNo(2).jobActive(true).build();
        when(jobLensRepository.findByProductionJobOrderItemId(1L)).thenReturn(List.of(
                lens(old, LensStatus.REMADE, 1L), lens(remake, LensStatus.DELIVERED, 1L), lens(remake, LensStatus.READY_TO_DELIVERY, 2L)));
        service.createShipment(lines(1), "SHIPPER", null, null, CS_USER);
        assertThat(savedItems).hasSize(1);
    }

    private final ProductionJob activeJob = ProductionJob.builder().id(32L).jobActive(true).build();

    private JobLens lens(ProductionJob job, LensStatus status) {
        return JobLens.builder().productionJob(job).lensStatus(status).build();
    }

    /** A lens of one order eye (real lenses always carry it; the latest attempt per eye is what ships). */
    private JobLens lens(ProductionJob job, LensStatus status, long orderEyeId) {
        return JobLens.builder().productionJob(job).lensStatus(status)
                .orderEye(vn.ipoms.entity.order.OrderEye.builder().id(orderEyeId).build()).build();
    }

    private List<CreateShipmentRequest.Item> lines(int pairQty) {
        return List.of(new CreateShipmentRequest.Item(1L, pairQty));
    }

    private void setStatus(OrderStatusCode code) {
        order.setOrderStatus(OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name()).build());
    }
}
