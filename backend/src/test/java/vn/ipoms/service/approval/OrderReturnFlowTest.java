package vn.ipoms.service.approval;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.approval.impl.ApprovalRequestServiceImpl;
import vn.ipoms.service.approval.impl.CreditRequestServiceImpl;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.impl.OrderOperationServiceImpl;
import vn.ipoms.service.order.impl.OrderStateMachineServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderReturnFlowTest {
    private static final long ACTOR_ID = 9L;
    private static final long ORDER_ID = 31L;
    private static final long DEALER_ID = 7L;
    private static final String APPROVAL_REASON = "a".repeat(500);
    private final Dealer dealer = Dealer.builder().id(DEALER_ID).codeStatus(DealerCodeStatus.VERIFIED)
            .creditLimit(BigDecimal.valueOf(10_000)).build();
    private final User actor = User.builder().id(ACTOR_ID).username("reviewer").build();
    private final RxOrderRepository orders = mock(RxOrderRepository.class);
    private final OrderStatusHistoryRepository history = mock(OrderStatusHistoryRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ApprovalRequestRepository approvals = mock(ApprovalRequestRepository.class);
    private final CreditRequestRepository credits = mock(CreditRequestRepository.class);
    private final RecallRequestRepository recalls = mock(RecallRequestRepository.class);
    private final OrderStatusRepository statuses = mock(OrderStatusRepository.class);
    private final OrderStateMachineServiceImpl transitions = new OrderStateMachineServiceImpl(orders, statuses, history, users);

    @BeforeEach
    void authenticate() {
        var principal = UserPrincipal.builder().id(ACTOR_ID).username(actor.getUsername()).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        when(users.findById(ACTOR_ID)).thenReturn(Optional.of(actor));
        when(users.getReferenceById(ACTOR_ID)).thenReturn(actor);
        when(statuses.findByCode("RETURNED")).thenReturn(Optional.of(status(OrderStatusCode.RETURNED)));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectingCreditReturnsTheOrderAndClosesDiscount() {
        RxOrder order = order(OrderStatusCode.PENDING);
        CreditRequest credit = credit(order);
        ApprovalRequest approval = approval(order);
        CreditCalculationService creditCalculation = mock(CreditCalculationService.class);
        when(creditCalculation.calculate(DEALER_ID, false)).thenAnswer(call -> {
            assertThat(order.getOrderStatus().getCode()).isEqualTo("RETURNED");
            return CreditStatusResponse.builder().openOrders(BigDecimal.ZERO).build();
        });
        when(credits.findById(11L)).thenReturn(Optional.of(credit));
        when(credits.saveAndFlush(credit)).thenReturn(credit);
        when(credits.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        when(approvals.findByRxOrderIdAndStatus(ORDER_ID, ApprovalStatus.PENDING)).thenReturn(List.of(approval));
        var service = new CreditRequestServiceImpl(credits, approvals, mock(DealerRepository.class),
                mock(SalesAssignmentRepository.class), creditCalculation, orders, transitions, users,
                mock(SystemParameterRepository.class), mock(StaleRequestCloser.class), mock(AttachmentRepository.class),
                mock(CodeGeneratorService.class),
                mock(vn.ipoms.repository.account.EmployeeRepository.class),
                mock(vn.ipoms.infrastructure.storage.FileStorageService.class));

        assertThat(service.reject(11L, rejection()).status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(approval.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertReturned(order, OrderStatusCode.PENDING, APPROVAL_REASON);
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectingDiscountReturnsTheOrderAndClosesCredit() {
        RxOrder order = order(OrderStatusCode.PENDING);
        CreditRequest credit = credit(order);
        ApprovalRequest approval = approval(order);
        when(approvals.findById(12L)).thenReturn(Optional.of(approval));
        when(approvals.saveAndFlush(approval)).thenReturn(approval);
        when(approvals.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        when(credits.findFirstByRxOrderIdAndStatus(ORDER_ID, ApprovalStatus.PENDING)).thenReturn(Optional.of(credit));
        var service = new ApprovalRequestServiceImpl(approvals, credits, mock(DealerRepository.class),
                mock(BranchRepository.class), orders, mock(WarrantyRequestRepository.class),
                mock(WarrantyTicketRepository.class), transitions, users, mock(StaleRequestCloser.class),
                mock(EmailService.class), mock(AttachmentRepository.class), mock(CodeGeneratorService.class),
                mock(PasswordEncoder.class), mock(SalesAssignmentRepository.class),
                mock(SystemParameterService.class));

        assertThat(service.reject(12L, rejection()).status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(credit.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertReturned(order, OrderStatusCode.PENDING, APPROVAL_REASON);
    }

    @Test
    void acceptingRecallReturnsTheOrderAndRecordsTheOriginalReason() {
        RxOrder order = order(OrderStatusCode.RECEIVED);
        order.setHoldCredit(false);
        order.setHoldDiscount(false);
        order.setHoldReason(null);

        var recall = RecallRequest.builder()
                .id(23L)
                .rxOrder(order)
                .status(RecallRequestStatus.PENDING)
                .reason("Correct the prescription")
                .build();

        when(recalls.findOrderIdByRequestId(23L)).thenReturn(Optional.of(ORDER_ID));
        when(orders.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        when(recalls.findById(23L)).thenReturn(Optional.of(recall));
        when(recalls.save(recall)).thenReturn(recall);

        var service = new OrderOperationServiceImpl(
                orders, mock(OrderItemRepository.class), mock(ReasonCategoryRepository.class),
                mock(CannotProduceReportRepository.class), recalls, users, transitions,
                mock(RxOrderStageRepository.class), mock(ProductionStageRepository.class),
                mock(EmailService.class));

        assertThat(service.decideRecallRequest(23L, true, null, ACTOR_ID).getStatus())
                .isEqualTo(RecallRequestStatus.APPROVED);
        assertReturned(order, OrderStatusCode.RECEIVED, recall.getReason());
    }

    @Test
    void rejectOrderReturnsReceivedOrderWithCannotProduceAndBlocksInvalidStateOrPendingRecall() {
        var cpReports = mock(CannotProduceReportRepository.class);
        var service = new OrderOperationServiceImpl(
                orders, mock(OrderItemRepository.class), mock(ReasonCategoryRepository.class),
                cpReports, recalls, users, transitions,
                mock(RxOrderStageRepository.class), mock(ProductionStageRepository.class),
                mock(EmailService.class));

        RxOrder receivedWithoutCp = order(OrderStatusCode.RECEIVED);
        receivedWithoutCp.setHoldCredit(false);
        receivedWithoutCp.setHoldDiscount(false);
        when(cpReports.findByRxOrderId(ORDER_ID)).thenReturn(List.of());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.rejectOrder(ORDER_ID, "Vượt giới hạn", ACTOR_ID))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.ORDER_STATE_CHANGED));

        RxOrder waitingBlankWithRecall = order(OrderStatusCode.WAITING_BLANK);
        waitingBlankWithRecall.setHoldCredit(false);
        waitingBlankWithRecall.setHoldDiscount(false);
        when(recalls.findByRxOrderIdAndStatus(ORDER_ID, RecallRequestStatus.PENDING))
                .thenReturn(Optional.of(RecallRequest.builder().id(30L).status(RecallRequestStatus.PENDING).build()));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.rejectOrder(ORDER_ID, "Đại lý không chờ", ACTOR_ID))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.RECALL_PENDING));

        RxOrder receivedWithCp = order(OrderStatusCode.RECEIVED);
        receivedWithCp.setHoldCredit(false);
        receivedWithCp.setHoldDiscount(false);
        when(cpReports.findByRxOrderId(ORDER_ID)).thenReturn(List.of(CannotProduceReport.builder().id(1L).build()));
        when(recalls.findByRxOrderIdAndStatus(ORDER_ID, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());

        service.rejectOrder(ORDER_ID, "Vượt khả năng mài", ACTOR_ID);

        assertThat(receivedWithCp.getOrderStatus().getCode()).isEqualTo("RETURNED");
        assertThat(receivedWithCp.getCloseReason()).isEqualTo("Vượt khả năng mài");
    }

    private RxOrder order(OrderStatusCode code) {
        var order = RxOrder.builder().id(ORDER_ID).dealer(dealer).orderStatus(status(code))
                .holdCredit(true).holdDiscount(true).holdReason("Awaiting review").build();
        when(orders.findByIdAndDeletedFalse(ORDER_ID)).thenReturn(Optional.of(order));
        return order;
    }

    private static OrderStatus status(OrderStatusCode code) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).build();
    }

    private CreditRequest credit(RxOrder order) {
        return CreditRequest.builder().id(11L).version(0).rxOrder(order).dealer(dealer)
                .snapCreditLimit(dealer.getCreditLimit()).snapCreditUsed(BigDecimal.ZERO)
                .snapOverdueCount(0L)
                .requestType(CreditRequestType.RELEASE_HELD_ORDER).status(ApprovalStatus.PENDING).build();
    }

    private ApprovalRequest approval(RxOrder order) {
        return ApprovalRequest.builder().id(12L).version(0).rxOrder(order)
                .requestType(ApprovalRequestType.ORDER_DISCOUNT).status(ApprovalStatus.PENDING).build();
    }

    private static RejectRequest rejection() {
        var request = new RejectRequest();
        request.setReason(APPROVAL_REASON);
        request.setVersion(0);
        return request;
    }

    private void assertReturned(RxOrder order, OrderStatusCode previous, String reason) {
        assertThat(order.getOrderStatus().getCode()).isEqualTo("RETURNED");
        assertThat(order.getCloseReason()).isNull();
        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(order.getHoldReason()).isNull();
        var recorded = ArgumentCaptor.forClass(OrderStatusHistory.class);
        verify(history).save(recorded.capture());
        var entry = recorded.getValue();
        assertThat(entry.getFromStatus().getCode()).isEqualTo(previous.name());
        assertThat(entry.getToStatus().getCode()).isEqualTo("RETURNED");
        assertThat(entry.getReason()).isEqualTo(reason);
        assertThat(entry.getChangedBy()).isSameAs(actor);
    }
}
