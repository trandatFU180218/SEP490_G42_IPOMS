package vn.ipoms.service.warranty;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.warranty.WarrantyTicketFilter;
import vn.ipoms.dto.response.warranty.WarrantyTicketDetailResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketItemResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRequestRowResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRowResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.warranty.impl.WarrantyTicketServiceImpl;
import vn.ipoms.util.DateTimeUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of WarrantyTicketServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class WarrantyTicketServiceImplTest {

    private static final Long ORDER_ID = 100L;
    private static final Long WARRANTY_ORDER_ID = 200L;
    private static final Long TICKET_ID = 1L;
    private static final Long CS_ID = 20L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 9, 0);
    private static final LocalDateTime DELIVERED_AT = LocalDateTime.of(2026, 11, 20, 10, 0);

    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private JobLensRepository jobLensRepository;

    @InjectMocks private WarrantyTicketServiceImpl service;

    private RxOrder order;
    private WarrantyTicket ticket;
    private MockedStatic<DateTimeUtils> clock;

    @BeforeEach
    void setUp() {
        clock = Mockito.mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);
        order = RxOrder.builder().id(ORDER_ID).orderCode("RX-100").orderStatus(status(OrderStatusCode.SUCCESS_DELIVERY))
                .dealer(Dealer.builder().id(7L).name("Sao Mai Optical").build())
                .branch(Branch.builder().id(9L).name("Sao Mai Branch 1").build()).build();
        ticket = WarrantyTicket.builder().id(TICKET_ID).ticketCode("WT-2611-001").rxOrder(order)
                .source(WarrantyTicketSource.AUTO).createdAt(DELIVERED_AT).build();
        lenient().when(codeGeneratorService.generateWarrantyTicketCode()).thenReturn("WT-2612-001");
        lenient().when(warrantyTicketRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        clock.close();
        SecurityContextHolder.clearContext();
    }

    // ---------- createWarrantyTicket ----------

    @Test
    @DisplayName("UTC001 createWarrantyTicket: automatic ticket of a delivered order")
    void createsAnAutomaticTicket() {
        lockedOrder();

        WarrantyTicket created = service.createWarrantyTicket(ORDER_ID, WarrantyTicketSource.AUTO, null);

        assertThat(created.getTicketCode()).isEqualTo("WT-2612-001");
        assertThat(created.getRxOrder()).isSameAs(order);
        assertThat(created.getSource()).isEqualTo(WarrantyTicketSource.AUTO);
        assertThat(created.getCreatedBy()).isNull();
        verify(warrantyTicketRepository).save(created);
    }

    @Test
    @DisplayName("UTC002 createWarrantyTicket: source MANUAL applies the manual rules")
    void createsAManualTicketFromTheSource() {
        lockedOrder();
        deliveredAt(DELIVERED_AT);

        WarrantyTicket created = service.createWarrantyTicket(ORDER_ID, WarrantyTicketSource.MANUAL, CS_ID);

        assertThat(created.getSource()).isEqualTo(WarrantyTicketSource.MANUAL);
        assertThat(created.getCreatedBy()).isEqualTo(CS_ID);
    }

    @Test
    @DisplayName("UTC003 createWarrantyTicket: order does not exist")
    void refusesAnUnknownOrder() {
        assertError(() -> service.createWarrantyTicket(999L, WarrantyTicketSource.AUTO, null),
                ErrorCode.RESOURCE_NOT_FOUND);
        verify(warrantyTicketRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC004 createWarrantyTicket: order already has a ticket")
    void refusesASecondTicket() {
        lockedOrder();
        when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(true);

        assertError(() -> service.createWarrantyTicket(ORDER_ID, WarrantyTicketSource.AUTO, null),
                ErrorCode.WARRANTY_TICKET_EXISTS);
        verify(warrantyTicketRepository, never()).save(any());
    }

    // ---------- createManualWarrantyTicket ----------

    @Test
    @DisplayName("UTC005 createManualWarrantyTicket: signed-in CS creates the ticket")
    void createsAManualTicketForTheSignedInUser() {
        signIn();
        lockedOrder();
        deliveredAt(DELIVERED_AT);

        WarrantyTicketResponse response = service.createManualWarrantyTicket(ORDER_ID);

        assertThat(response.getTicketCode()).isEqualTo("WT-2612-001");
        assertThat(response.getRxOrderId()).isEqualTo(ORDER_ID);
        assertThat(response.getSource()).isEqualTo(WarrantyTicketSource.MANUAL);
        assertThat(response.getCreatedById()).isEqualTo(CS_ID);
    }

    @Test
    @DisplayName("UTC006 createManualWarrantyTicket: older order without a delivery record")
    void usesTheDeliveredDateOfTheOrder() {
        lockedOrder();
        order.setDeliveredDate(DELIVERED_AT);

        WarrantyTicket created = service.createManualWarrantyTicket(ORDER_ID, CS_ID);

        assertThat(created.getSource()).isEqualTo(WarrantyTicketSource.MANUAL);
        verify(warrantyTicketRepository).save(created);
    }

    @Test
    @DisplayName("UTC007 createManualWarrantyTicket: not signed in")
    void manualTicketNeedsASignedInUser() {
        assertError(() -> service.createManualWarrantyTicket(ORDER_ID), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(rxOrderRepository);
    }

    @Test
    @DisplayName("UTC008 createManualWarrantyTicket: no CS user id")
    void manualTicketNeedsAUserId() {
        assertError(() -> service.createManualWarrantyTicket(ORDER_ID, null), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(rxOrderRepository);
    }

    @Test
    @DisplayName("UTC009 createManualWarrantyTicket: order is not delivered yet")
    void refusesAnUndeliveredOrder() {
        lockedOrder();
        order.setOrderStatus(status(OrderStatusCode.ON_DELIVERING));

        assertError(() -> service.createManualWarrantyTicket(ORDER_ID, CS_ID), ErrorCode.ORDER_STATE_CHANGED);
        verify(warrantyTicketRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC010 createManualWarrantyTicket: warranty order \"-BH\"")
    void refusesAWarrantyOrder() {
        lockedOrder();
        order.setWarrantyRequest(request(5L, WarrantyProcessingStatus.CLOSED));

        assertError(() -> service.createManualWarrantyTicket(ORDER_ID, CS_ID), ErrorCode.ORDER_STATE_CHANGED);
        verify(warrantyTicketRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC011 createManualWarrantyTicket: no delivered date")
    void refusesAnOrderWithoutADeliveredDate() {
        lockedOrder();

        assertError(() -> service.createManualWarrantyTicket(ORDER_ID, CS_ID), ErrorCode.ORDER_STATE_CHANGED);
        verify(warrantyTicketRepository, never()).save(any());
    }

    // ---------- closeRequestsForDeliveredRemake ----------

    @Test
    @DisplayName("UTC012 closeRequestsForDeliveredRemake: warranty order closes its own request")
    void warrantyOrderClosesItsRequest() {
        WarrantyRequest request = request(5L, WarrantyProcessingStatus.CHARGEABLE);
        warrantyOrder(request);

        assertThat(service.closeRequestsForDeliveredRemake(WARRANTY_ORDER_ID)).containsExactly(request);

        assertClosed(request);
        verify(warrantyRequestRepository, never()).findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(anyLong());
    }

    @Test
    @DisplayName("UTC013 closeRequestsForDeliveredRemake: original order closes only the requests in production")
    void originalOrderClosesTheRequestsInProduction() {
        WarrantyRequest remade = request(6L, WarrantyProcessingStatus.IN_PRODUCTION);
        WarrantyRequest awaitingQc = request(7L, WarrantyProcessingStatus.AWAITING_QC);
        when(rxOrderRepository.findByIdAndDeletedFalse(ORDER_ID)).thenReturn(Optional.of(order));
        when(warrantyRequestRepository.findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(ORDER_ID))
                .thenReturn(List.of(remade, awaitingQc));

        assertThat(service.closeRequestsForDeliveredRemake(ORDER_ID)).containsExactly(remade);

        assertClosed(remade);
        assertThat(awaitingQc.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.AWAITING_QC);
        assertThat(awaitingQc.getClosedAt()).isNull();
    }

    @Test
    @DisplayName("UTC014 closeRequestsForDeliveredRemake: request already closed")
    void leavesAClosedRequestUnchanged() {
        WarrantyRequest request = request(8L, WarrantyProcessingStatus.CLOSED);
        warrantyOrder(request);

        assertThat(service.closeRequestsForDeliveredRemake(WARRANTY_ORDER_ID)).isEmpty();
        assertThat(request.getClosedAt()).isNull();
    }

    @Test
    @DisplayName("UTC015 closeRequestsForDeliveredRemake: request rejected by QC")
    void leavesARejectedRequestUnchanged() {
        WarrantyRequest request = request(8L, WarrantyProcessingStatus.REJECTED);
        warrantyOrder(request);

        assertThat(service.closeRequestsForDeliveredRemake(WARRANTY_ORDER_ID)).isEmpty();
        assertThat(request.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.REJECTED);
    }

    @Test
    @DisplayName("UTC016 closeRequestsForDeliveredRemake: order does not exist")
    void closingNeedsAnOrder() {
        assertError(() -> service.closeRequestsForDeliveredRemake(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- searchTickets ----------

    @Test
    @DisplayName("UTC017 searchTickets: automatic ticket with new and ongoing requests")
    void listsAnAutomaticTicket() {
        WarrantyTicketFilter filter = new WarrantyTicketFilter();
        filter.setSource(WarrantyTicketSource.AUTO);
        found(ticket);
        deliveryRow(DELIVERED_AT);
        requestCounts(2L, 1L);

        var page = service.searchTickets(filter, PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).containsExactly(new WarrantyTicketRowResponse(
                TICKET_ID, "WT-2611-001", ORDER_ID, "RX-100", "Sao Mai Optical", "Sao Mai Branch 1",
                DELIVERED_AT, LocalDateTime.of(2027, 11, 20, 10, 0), 2L, true, "System", DELIVERED_AT));
        verifyNoInteractions(employeeRepository);
    }

    @Test
    @DisplayName("UTC018 searchTickets: manual ticket of an order without a branch")
    void listsAManualTicket() {
        ticket.setSource(WarrantyTicketSource.MANUAL);
        ticket.setCreatedBy(CS_ID);
        order.setBranch(null);
        order.setDeliveredDate(LocalDateTime.of(2026, 11, 15, 8, 0));
        found(ticket);
        requestCounts(0L, 0L);
        when(employeeRepository.findByUserIdIn(List.of(CS_ID))).thenReturn(List.of(
                Employee.builder().employeeCode("CS01").user(User.builder().id(CS_ID).build()).build()));

        var row = service.searchTickets(new WarrantyTicketFilter(), PageRequest.of(0, 20)).getContent().get(0);

        assertThat(row.createdBy()).isEqualTo("CS01");
        assertThat(row.branchName()).isNull();
        assertThat(row.deliveredAt()).isEqualTo(LocalDateTime.of(2026, 11, 15, 8, 0));
        assertThat(row.validUntil()).isEqualTo(LocalDateTime.of(2027, 11, 15, 8, 0));
        assertThat(row.newRequestCount()).isZero();
        assertThat(row.hasOngoingRequest()).isFalse();
    }

    @Test
    @DisplayName("UTC019 searchTickets: order without delivered date and requests")
    void listsATicketWithoutADeliveredDate() {
        found(ticket);

        var row = service.searchTickets(new WarrantyTicketFilter(), PageRequest.of(0, 20)).getContent().get(0);

        assertThat(row.deliveredAt()).isNull();
        assertThat(row.validUntil()).isNull();
        assertThat(row.newRequestCount()).isZero();
        assertThat(row.hasOngoingRequest()).isFalse();
    }

    @Test
    @DisplayName("UTC020 searchTickets: no ticket matches")
    void listsNothing() {
        found();

        var page = service.searchTickets(new WarrantyTicketFilter(), PageRequest.of(0, 20));

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
        verifyNoInteractions(deliveryItemRepository, warrantyRequestRepository);
    }

    // ---------- getTicketDetail ----------

    @Test
    @DisplayName("UTC021 getTicketDetail: covered lines and linked requests")
    void showsTheCoveredLinesAndRequests() {
        OrderItem first = item(11L, "Daisy 1.60 AR", EyeSide.R, EyeSide.L);
        OrderItem second = item(12L, null);
        when(warrantyTicketRepository.findWithDetailsById(TICKET_ID)).thenReturn(Optional.of(ticket));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(ORDER_ID)).thenReturn(List.of(first, second));
        when(productionJobRepository.findByRxOrderId(ORDER_ID)).thenReturn(List.of(
                job(33L, first, AttemptType.REMAKE, 2, "JOB-1003"),
                job(32L, first, AttemptType.ORIGINAL, 1, "JOB-1002"),
                job(31L, first, AttemptType.ORIGINAL, 1, "JOB-1001")));
        when(warrantyRequestRepository.findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(ORDER_ID))
                .thenReturn(List.of(linkedRequest(52L, "WR-2612-002", second),
                        linkedRequest(51L, "WR-2612-001", first)));

        WarrantyTicketDetailResponse detail = service.getTicketDetail(TICKET_ID);

        assertThat(detail.ticket().ticketCode()).isEqualTo("WT-2611-001");
        assertThat(detail.items()).containsExactly(
                new WarrantyTicketItemResponse(11L, "Daisy 1.60 AR", List.of(EyeSide.R, EyeSide.L), "JOB-1001"),
                new WarrantyTicketItemResponse(12L, null, List.of(), null));
        assertThat(detail.requests()).containsExactly(
                new WarrantyTicketRequestRowResponse(52L, "WR-2612-002", NOW, "dealer", 12L, null, WarrantyEye.R,
                        "Coating", WarrantyRequestStatus.SUBMITTED, null, OldLensStatus.NOT_SENT, null, null),
                new WarrantyTicketRequestRowResponse(51L, "WR-2612-001", NOW, "dealer", 11L, "Daisy 1.60 AR",
                        WarrantyEye.R, "Coating", WarrantyRequestStatus.SUBMITTED, null, OldLensStatus.NOT_SENT,
                        null, null));
    }

    @Test
    @DisplayName("UTC022 getTicketDetail: cancelled line is not covered")
    void leavesOutACancelledLine() {
        ProductionJob active = ProductionJob.builder().id(31L).jobActive(true).build();
        ProductionJob stopped = ProductionJob.builder().id(32L).jobActive(false).build();
        when(warrantyTicketRepository.findWithDetailsById(TICKET_ID)).thenReturn(Optional.of(ticket));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(ORDER_ID))
                .thenReturn(List.of(item(11L, "Daisy 1.60 AR"), item(12L, "Daisy 1.60 AR")));
        when(jobLensRepository.findByProductionJobOrderItemId(11L)).thenReturn(List.of(
                JobLens.builder().productionJob(active).lensStatus(LensStatus.DELIVERED).build()));
        when(jobLensRepository.findByProductionJobOrderItemId(12L)).thenReturn(List.of(
                JobLens.builder().productionJob(stopped).lensStatus(LensStatus.CANCELLED).build()));

        WarrantyTicketDetailResponse detail = service.getTicketDetail(TICKET_ID);

        assertThat(detail.items()).extracting(WarrantyTicketItemResponse::itemId).containsExactly(11L);
        assertThat(detail.requests()).isEmpty();
    }

    @Test
    @DisplayName("UTC023 getTicketDetail: ticket does not exist")
    void detailNeedsATicket() {
        assertError(() -> service.getTicketDetail(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getTicketDetailByOrderId ----------

    @Test
    @DisplayName("UTC024 getTicketDetailByOrderId: original order")
    void findsTheTicketOfAnOrder() {
        when(rxOrderRepository.findByIdAndDeletedFalse(ORDER_ID)).thenReturn(Optional.of(order));
        when(warrantyTicketRepository.findByRxOrderId(ORDER_ID)).thenReturn(Optional.of(ticket));

        WarrantyTicketDetailResponse detail = service.getTicketDetailByOrderId(ORDER_ID);

        assertThat(detail.ticket().id()).isEqualTo(TICKET_ID);
        assertThat(detail.ticket().orderId()).isEqualTo(ORDER_ID);
    }

    @Test
    @DisplayName("UTC025 getTicketDetailByOrderId: warranty order shows the ticket of the original order")
    void findsTheTicketOfTheOriginalOrder() {
        WarrantyRequest request = request(5L, WarrantyProcessingStatus.CHARGEABLE);
        request.setOrderItem(item(11L, "Daisy 1.60 AR"));
        warrantyOrder(request);
        when(warrantyTicketRepository.findByRxOrderId(ORDER_ID)).thenReturn(Optional.of(ticket));

        WarrantyTicketDetailResponse detail = service.getTicketDetailByOrderId(WARRANTY_ORDER_ID);

        assertThat(detail.ticket().id()).isEqualTo(TICKET_ID);
        assertThat(detail.ticket().orderId()).isEqualTo(ORDER_ID);
    }

    @Test
    @DisplayName("UTC026 getTicketDetailByOrderId: order does not exist")
    void detailByOrderNeedsAnOrder() {
        assertError(() -> service.getTicketDetailByOrderId(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC027 getTicketDetailByOrderId: order has no ticket")
    void detailByOrderNeedsATicket() {
        when(rxOrderRepository.findByIdAndDeletedFalse(ORDER_ID)).thenReturn(Optional.of(order));

        assertError(() -> service.getTicketDetailByOrderId(ORDER_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- deleteTicket ----------

    @Test
    @DisplayName("UTC028 deleteTicket: signed-in CS deletes a ticket without requests")
    void deletesATicket() {
        signIn();
        storedTicket();

        service.deleteTicket(TICKET_ID, " Duplicate ticket ");

        assertThat(ticket.getDeletedAt()).isEqualTo(NOW);
        assertThat(ticket.getDeletedBy()).isEqualTo(CS_ID);
        assertThat(ticket.getDeleteReason()).isEqualTo("Duplicate ticket");
    }

    @Test
    @DisplayName("UTC029 deleteTicket: reason of 255 characters")
    void acceptsTheLongestReason() {
        storedTicket();

        service.deleteTicket(TICKET_ID, CS_ID, "a".repeat(255));

        assertThat(ticket.getDeleteReason()).hasSize(255);
        assertThat(ticket.getDeletedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("UTC030 deleteTicket: reason of 256 characters")
    void refusesATooLongReason() {
        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, "a".repeat(256)), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(warrantyTicketRepository);
    }

    @Test
    @DisplayName("UTC031 deleteTicket: blank reason")
    void refusesABlankReason() {
        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, "  "), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(warrantyTicketRepository);
    }

    @Test
    @DisplayName("UTC032 deleteTicket: no reason")
    void refusesAMissingReason() {
        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, null), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(warrantyTicketRepository);
    }

    @Test
    @DisplayName("UTC033 deleteTicket: not signed in")
    void deletingNeedsASignedInUser() {
        assertError(() -> service.deleteTicket(TICKET_ID, "Duplicate ticket"), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(warrantyTicketRepository);
    }

    @Test
    @DisplayName("UTC034 deleteTicket: no CS user id")
    void deletingNeedsAUserId() {
        assertError(() -> service.deleteTicket(TICKET_ID, null, "Duplicate ticket"), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(warrantyTicketRepository);
    }

    @Test
    @DisplayName("UTC035 deleteTicket: ticket does not exist")
    void deletingNeedsATicket() {
        assertError(() -> service.deleteTicket(999L, CS_ID, "Duplicate ticket"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC036 deleteTicket: order of the ticket was deleted")
    void deletingNeedsAnOrder() {
        when(warrantyTicketRepository.findById(TICKET_ID)).thenReturn(Optional.of(ticket));

        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, "Duplicate ticket"), ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(ticket.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("UTC037 deleteTicket: ticket was replaced by another one meanwhile")
    void refusesAReplacedTicket() {
        when(warrantyTicketRepository.findById(TICKET_ID)).thenReturn(Optional.of(ticket));
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        WarrantyTicket replacement = WarrantyTicket.builder().id(2L).rxOrder(order).build();
        when(warrantyTicketRepository.findByRxOrderId(ORDER_ID)).thenReturn(Optional.of(replacement));

        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, "Duplicate ticket"), ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(replacement.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("UTC038 deleteTicket: ticket has a warranty request")
    void refusesATicketWithRequests() {
        storedTicket();
        when(warrantyRequestRepository.existsByOrderItemRxOrderId(ORDER_ID)).thenReturn(true);

        assertError(() -> service.deleteTicket(TICKET_ID, CS_ID, "Duplicate ticket"),
                ErrorCode.WARRANTY_TICKET_HAS_REQUESTS);
        assertThat(ticket.getDeletedAt()).isNull();
    }

    // ---------- data ----------

    private void signIn() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_CS"));
        var principal = UserPrincipal.builder().id(CS_ID).username("cs01").authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void lockedOrder() {
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
    }

    private void deliveredAt(LocalDateTime time) {
        when(deliveryItemRepository.findLatestSuccessfulDeliveryAt(ORDER_ID, DeliveryStatus.SUCCESS))
                .thenReturn(Optional.of(time));
    }

    private void warrantyOrder(WarrantyRequest request) {
        RxOrder warrantyOrder = RxOrder.builder().id(WARRANTY_ORDER_ID).orderCode("RX-100-BH")
                .warrantyRequest(request).build();
        when(rxOrderRepository.findByIdAndDeletedFalse(WARRANTY_ORDER_ID)).thenReturn(Optional.of(warrantyOrder));
    }

    private void storedTicket() {
        lockedOrder();
        when(warrantyTicketRepository.findById(TICKET_ID)).thenReturn(Optional.of(ticket));
        when(warrantyTicketRepository.findByRxOrderId(ORDER_ID)).thenReturn(Optional.of(ticket));
    }

    private void found(WarrantyTicket... tickets) {
        when(warrantyTicketRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tickets), PageRequest.of(0, 20), tickets.length));
    }

    private void deliveryRow(LocalDateTime time) {
        var row = Mockito.mock(DeliveryItemRepository.LatestDeliveryDate.class);
        when(row.getOrderId()).thenReturn(ORDER_ID);
        when(row.getDeliveredAt()).thenReturn(time);
        when(deliveryItemRepository.findLatestSuccessfulDeliveryDates(List.of(ORDER_ID), DeliveryStatus.SUCCESS))
                .thenReturn(List.of(row));
    }

    private void requestCounts(long submitted, long ongoing) {
        var row = Mockito.mock(WarrantyRequestRepository.TicketRequestCounts.class);
        when(row.getOrderId()).thenReturn(ORDER_ID);
        when(row.getNewRequestCount()).thenReturn(submitted);
        when(row.getOngoingRequestCount()).thenReturn(ongoing);
        when(warrantyRequestRepository.countRequestsByOrderIds(eq(List.of(ORDER_ID)),
                eq(WarrantyRequestStatus.SUBMITTED), eq(WarrantyRequestStatus.ACCEPTED),
                eq(WarrantyProcessingStatus.CLOSED))).thenReturn(List.of(row));
    }

    private OrderItem item(Long id, String productName, EyeSide... sides) {
        OrderItem item = OrderItem.builder().id(id).rxOrder(order)
                .lensProduct(productName == null ? null : LensProduct.builder().nameDaisy(productName).build())
                .build();
        for (EyeSide side : sides) {
            item.addEye(OrderEye.builder().side(side).build());
        }
        return item;
    }

    private static ProductionJob job(Long id, OrderItem item, AttemptType type, int attemptNo, String jobNo) {
        return ProductionJob.builder().id(id).orderItem(item).attemptType(type).attemptNo(attemptNo).jobNo(jobNo)
                .build();
    }

    private static WarrantyRequest linkedRequest(Long id, String code, OrderItem item) {
        return WarrantyRequest.builder().id(id).requestCode(code).orderItem(item).eye(WarrantyEye.R)
                .requestedAt(NOW).requestedBy(User.builder().username("dealer").build())
                .defectGroup(DefectGroup.builder().name("Coating").build()).build();
    }

    private static WarrantyRequest request(Long id, WarrantyProcessingStatus status) {
        return WarrantyRequest.builder().id(id).processingStatus(status).build();
    }

    private static OrderStatus status(OrderStatusCode code) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).build();
    }

    private static void assertClosed(WarrantyRequest request) {
        assertThat(request.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CLOSED);
        assertThat(request.getClosedAt()).isEqualTo(NOW);
        assertThat(request.getCloseReason()).isEqualTo("Warranty remake delivered");
    }

    private static void assertError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(code);
    }
}
