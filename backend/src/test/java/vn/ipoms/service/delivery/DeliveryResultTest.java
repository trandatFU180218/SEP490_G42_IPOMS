package vn.ipoms.service.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.delivery.DeliveryRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.delivery.impl.DeliveryServiceImpl;
import vn.ipoms.service.finance.PrepaymentAllocationService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.warranty.WarrantyTicketService;

/**
 * UC-CS-03 Record Delivery Result with several deliveries per order (DR-13): order status after each result, cancelled
 * lines (UC-LL-08) left out of "every pair delivered". Deliveries and their pairs live in memory; the state machine
 * mock applies the target status.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DeliveryResultTest {
    private static final long CS_USER = 9L;
    private static final long ORDER_ID = 100L;

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private WarrantyTicketService warrantyTicketService;
    @Mock private PrepaymentAllocationService prepaymentAllocationService;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private JobLensRepository jobLensRepository;

    private DeliveryServiceImpl service;
    private RxOrder order;
    private final Map<Long, OrderItem> items = new LinkedHashMap<>();
    private final Map<Long, Delivery> deliveries = new HashMap<>();
    /** deliveryId → (orderItemId → pairs). */
    private final Map<Long, Map<Long, Integer>> pairs = new HashMap<>();
    private final Map<Long, List<JobLens>> lenses = new HashMap<>();
    /** Status changes actually applied to the order. */
    private final List<OrderStatusCode> transitions = new ArrayList<>();

    private final ProductionJob activeJob = ProductionJob.builder().id(32L).jobActive(true).build();
    private final ProductionJob stoppedJob = ProductionJob.builder().id(31L).jobActive(false).build();

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        service = new DeliveryServiceImpl(deliveryRepository, deliveryItemRepository, orderItemRepository,
                userRepository, codeGeneratorService, orderStateMachineService, warrantyTicketService,
                prepaymentAllocationService, rxOrderRepository, warrantyTicketRepository, attachmentRepository,
                fileStorageService, jobLensRepository);

        order = RxOrder.builder().id(ORDER_ID).orderCode("RX-100").build();
        setStatus(OrderStatusCode.ON_DELIVERING);

        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(userRepository.findById(CS_USER)).thenReturn(Optional.of(User.builder().id(CS_USER).build()));
        when(deliveryRepository.findByIdForUpdate(anyLong()))
                .thenAnswer(call -> Optional.ofNullable(deliveries.get(call.<Long>getArgument(0))));
        when(deliveryRepository.saveAndFlush(any(Delivery.class))).thenAnswer(call -> call.getArgument(0));
        when(deliveryItemRepository.findOrderIdsByDeliveryId(anyLong())).thenReturn(List.of(ORDER_ID));
        when(fileStorageService.store(any(), anyString())).thenReturn("delivery-proofs/pod.jpg");
        when(attachmentRepository.save(any(Attachment.class))).thenAnswer(call -> call.getArgument(0));
        when(jobLensRepository.findByProductionJobOrderItemId(anyLong()))
                .thenAnswer(call -> lenses.getOrDefault(call.<Long>getArgument(0), List.of()));
        when(deliveryItemRepository.findItemIdsWithUndeliveredPairs(ORDER_ID, DeliveryStatus.SUCCESS))
                .thenAnswer(call -> items.values().stream()
                        .filter(item -> item.getQuantity() > deliveredPairs(item.getId()))
                        .map(OrderItem::getId).toList());
        when(deliveryItemRepository.countDeliveriesByOrderIdAndStatus(ORDER_ID, DeliveryStatus.ON_DELIVERING))
                .thenAnswer(call -> deliveries.values().stream()
                        .filter(delivery -> delivery.getStatus() == DeliveryStatus.ON_DELIVERING).count());
        when(deliveryItemRepository.existsByOrderItemIdInAndDeliveryStatus(any(), eq(DeliveryStatus.FAILED)))
                .thenAnswer(call -> deliveries.values().stream()
                        .filter(delivery -> delivery.getStatus() == DeliveryStatus.FAILED)
                        .anyMatch(delivery -> call.<Collection<Long>>getArgument(0).stream()
                                .anyMatch(pairs.get(delivery.getId())::containsKey)));
        when(orderStateMachineService.transition(eq(ORDER_ID), any(), any(), eq(CS_USER))).thenAnswer(call -> {
            OrderStatusCode target = call.getArgument(1);
            if (!target.name().equals(order.getOrderStatus().getCode())) {
                setStatus(target);
                transitions.add(target);
            }
            return null;
        });
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void cancelledLineDoesNotHoldBackSuccessDeliveryAndTheTicketIsCreated() {
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        // Line 2 cancelled by the Lab Leader (UC-LL-08): both lenses CANCELLED, job stopped.
        items.put(2L, OrderItem.builder().id(2L).rxOrder(order).quantity(1).build());
        lenses.put(2L, List.of(lens(stoppedJob, LensStatus.CANCELLED), lens(stoppedJob, LensStatus.CANCELLED)));
        delivery(501L, Map.of(1L, 1));

        service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER);

        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.SUCCESS_DELIVERY.name());
        verify(warrantyTicketService).createWarrantyTicket(ORDER_ID, WarrantyTicketSource.AUTO, null);
        verify(warrantyTicketService, never()).closeRequestsForDeliveredRemake(anyLong());
    }

    @Test
    void deliveredWarrantyOrderClosesItsWarrantyRequestAndCreatesNoTicket() {
        order.setWarrantyRequest(WarrantyRequest.builder().id(5L).build());
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));

        service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER);

        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.SUCCESS_DELIVERY.name());
        verify(warrantyTicketService).closeRequestsForDeliveredRemake(ORDER_ID);
        verify(warrantyTicketService, never()).createWarrantyTicket(anyLong(), any(), isNull());
    }

    @Test
    void deliveredRemakeOfAnOrderWithATicketClosesTheRequest() {
        when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(true);
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));

        service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER);

        verify(warrantyTicketService).closeRequestsForDeliveredRemake(ORDER_ID);
        verify(warrantyTicketService, never()).createWarrantyTicket(anyLong(), any(), isNull());
    }

    @Test
    void failWhileAnotherDeliveryIsOnTheWayKeepsOnDeliveringThenItsSuccessGivesFailDelivery() {
        line(1L, 2, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1)); // A
        delivery(502L, Map.of(1L, 1)); // B

        service.recordFailure(501L, "Dealer closed", CS_USER);
        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.ON_DELIVERING.name());
        assertThat(transitions).isEmpty();

        service.recordSuccess(502L, Instant.now().minusSeconds(60), photos(), CS_USER);
        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.FAIL_DELIVERY.name());
        assertThat(transitions).containsExactly(OrderStatusCode.FAIL_DELIVERY);
        verify(warrantyTicketService, never()).createWarrantyTicket(anyLong(), any(), isNull());
    }

    @Test
    void firstPairDeliveredWhileTheSecondWasNeverSentKeepsOnDelivering() {
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        line(2L, 1, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));

        service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER);
        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.ON_DELIVERING.name());
        assertThat(transitions).isEmpty();
        verify(warrantyTicketService, never()).createWarrantyTicket(anyLong(), any(), isNull());

        delivery(502L, Map.of(2L, 1));
        service.recordSuccess(502L, Instant.now().minusSeconds(60), photos(), CS_USER);
        assertThat(transitions).containsExactly(OrderStatusCode.SUCCESS_DELIVERY);
        verify(warrantyTicketService).createWarrantyTicket(ORDER_ID, WarrantyTicketSource.AUTO, null);
    }

    @Test
    void firstPairDeliveredThenTheSecondFailingGivesFailDelivery() {
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        line(2L, 1, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));
        service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER);

        delivery(502L, Map.of(2L, 1));
        service.recordFailure(502L, "Dealer closed", CS_USER);

        assertThat(transitions).containsExactly(OrderStatusCode.FAIL_DELIVERY);
    }

    @Test
    void failedPairsSentAgainAndDeliveredGiveSuccessDelivery() {
        line(1L, 2, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1)); // A
        delivery(502L, Map.of(1L, 1)); // B
        service.recordFailure(501L, "Dealer closed", CS_USER);
        service.recordSuccess(502L, Instant.now().minusSeconds(60), photos(), CS_USER);
        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.FAIL_DELIVERY.name());

        // A sent again (UC-CS-08 from Fail Delivery moves the order back to On Delivering).
        delivery(503L, Map.of(1L, 1));
        setStatus(OrderStatusCode.ON_DELIVERING);
        service.recordSuccess(503L, Instant.now().minusSeconds(60), photos(), CS_USER);

        assertThat(order.getOrderStatus().getCode()).isEqualTo(OrderStatusCode.SUCCESS_DELIVERY.name());
        verify(warrantyTicketService).createWarrantyTicket(ORDER_ID, WarrantyTicketSource.AUTO, null);
    }

    @Test
    void resultOnAFailDeliveryOrderIsRejectedWithConflict() {
        // UC-CS-03 precondition: the order is On Delivering (Table 2.7 has no Fail → Success).
        line(1L, 2, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));
        setStatus(OrderStatusCode.FAIL_DELIVERY);

        assertThatThrownBy(() -> service.recordSuccess(501L, Instant.now().minusSeconds(60), photos(), CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        assertThatThrownBy(() -> service.recordFailure(501L, "Dealer closed", CS_USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        assertThat(transitions).isEmpty();
        assertThat(deliveries.get(501L).getStatus()).isEqualTo(DeliveryStatus.ON_DELIVERING);
    }

    @Test
    void lastDeliveryFailingGivesFailDelivery() {
        line(1L, 1, LensStatus.READY_TO_DELIVERY);
        delivery(501L, Map.of(1L, 1));

        service.recordFailure(501L, "Wrong address", CS_USER);

        assertThat(transitions).containsExactly(OrderStatusCode.FAIL_DELIVERY);
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.FAIL_DELIVERY, "Wrong address", CS_USER);
    }

    private long deliveredPairs(Long itemId) {
        return pairs.entrySet().stream()
                .filter(entry -> deliveries.get(entry.getKey()).getStatus() == DeliveryStatus.SUCCESS)
                .mapToLong(entry -> entry.getValue().getOrDefault(itemId, 0))
                .sum();
    }

    private void line(Long itemId, int quantity, LensStatus lensStatus) {
        items.put(itemId, OrderItem.builder().id(itemId).rxOrder(order).quantity(quantity).build());
        lenses.put(itemId, List.of(lens(activeJob, lensStatus), lens(activeJob, lensStatus)));
    }

    private void delivery(Long id, Map<Long, Integer> linePairs) {
        deliveries.put(id, Delivery.builder().id(id).shipmentNo("SH-2611-" + id)
                .status(DeliveryStatus.ON_DELIVERING).createdBy(CS_USER).build());
        pairs.put(id, linePairs);
    }

    private JobLens lens(ProductionJob job, LensStatus status) {
        return JobLens.builder().productionJob(job).lensStatus(status).build();
    }

    private List<MultipartFile> photos() {
        return List.of(new MockMultipartFile("files", "pod.jpg", "image/jpeg", new byte[] {1, 2, 3}));
    }

    private void setStatus(OrderStatusCode code) {
        order.setOrderStatus(OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name()).build());
    }
}
