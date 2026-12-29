package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import vn.ipoms.dto.request.order.WithdrawRxOrderRequest;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.impl.OrderOperationServiceImpl;
import vn.ipoms.service.order.impl.OrderStateMachineServiceImpl;
import vn.ipoms.service.order.impl.RxOrderServiceImpl;

/** UC-DE-13 step 3.2: the entrant withdraws a returned order. */
class WithdrawReturnedOrderTest {
    private static final long ORDER = 31L;
    private static final long USER = 9L;

    private final Map<Class<?>, Object> mocks = new HashMap<>();
    private RxOrderServiceImpl service;
    private RxOrder order;

    @BeforeEach
    void setUp() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        // The real state machine and order operations, every other dependency is a mock.
        mocks.put(OrderStateMachineService.class, create(OrderStateMachineServiceImpl.class));
        mocks.put(OrderOperationService.class, create(OrderOperationServiceImpl.class));
        service = RxOrderServiceTestFactory.create(RxOrderServiceImpl.class, this::get);

        order = RxOrder.builder().id(ORDER).orderCode("DLR-1-2612-001").version(4)
                .orderStatus(status(OrderStatusCode.RETURNED)).holdCredit(true).holdDiscount(true).holdReason("held")
                .dealer(Dealer.builder().id(7L).dealerCode("DLR-1").name("Dealer").build())
                .discountInput(DiscountInput.PERCENT).discountPct(BigDecimal.TEN).retailTotal(BigDecimal.ZERO)
                .totalAmount(BigDecimal.ZERO).discountAmount(BigDecimal.ZERO).items(new ArrayList<>()).build();
        when(get(RxOrderRepository.class).findByIdAndDeletedFalseForUpdate(ORDER)).thenReturn(Optional.of(order));
        when(get(RxOrderRepository.class).findByIdAndDeletedFalse(ORDER)).thenReturn(Optional.of(order));
        when(get(OrderStatusRepository.class).findByCode("CANCELLED")).thenReturn(Optional.of(status(OrderStatusCode.CANCELLED)));
        when(get(UserRepository.class).findById(USER)).thenReturn(Optional.of(User.builder().id(USER).username("dealer").build()));
        when(get(UserRepository.class).findActiveRecipientsByRoleCode("CS"))
                .thenReturn(List.of(User.builder().id(5L).email("cs@example.com").build()));
        inScope(true);
        signIn("DEALER");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("UTC_ORD_001 [Normal]: Người đặt rút đơn Returned thì đơn Cancelled, có lịch sử, lý do, bỏ cờ giữ đơn, báo CS")
    void withdrawnOrderIsCancelled() {
        CreditRequest credit = CreditRequest.builder().id(1L).status(ApprovalStatus.PENDING).build();
        when(get(CreditRequestRepository.class).findFirstByRxOrderIdAndStatus(ORDER, ApprovalStatus.PENDING))
                .thenReturn(Optional.of(credit));

        service.withdrawReturnedOrder(ORDER, new WithdrawRxOrderRequest("  Khách đổi ý  ", 4));

        assertThat(order.getOrderStatus().getCode()).isEqualTo("CANCELLED");
        assertThat(order.getCloseReason()).isEqualTo("Khách đổi ý");
        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(credit.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        ArgumentCaptor<OrderStatusHistory> history = ArgumentCaptor.forClass(OrderStatusHistory.class);
        verify(get(OrderStatusHistoryRepository.class)).save(history.capture());
        assertThat(history.getValue().getFromStatus().getCode()).isEqualTo("RETURNED");
        assertThat(history.getValue().getToStatus().getCode()).isEqualTo("CANCELLED");
        assertThat(history.getValue().getReason()).isEqualTo("Khách đổi ý");
        assertThat(history.getValue().getChangedBy().getId()).isEqualTo(USER);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(get(EmailService.class)).send(any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("UTC_ORD_002 [Abnormal]: Người ngoài phạm vi đơn bị từ chối 403 (MSG-CM-23)")
    void outsideTheScopeIsForbidden() {
        inScope(false);
        for (String role : List.of("DEALER", "BRANCH", "SALES")) {
            signIn(role);
            assertRefused(new WithdrawRxOrderRequest("Lý do", 4), ErrorCode.FORBIDDEN, 403);
        }
    }

    @Test
    @DisplayName("UTC_ORD_003 [Abnormal]: Đơn không còn Returned bị từ chối 409")
    void anotherStatusIsRefused() {
        for (OrderStatusCode code : List.of(OrderStatusCode.PENDING, OrderStatusCode.RECEIVED, OrderStatusCode.CANCELLED)) {
            order.setOrderStatus(status(code));
            assertRefused(new WithdrawRxOrderRequest("Lý do", 4), ErrorCode.ORDER_STATE_CHANGED, 409);
        }
    }

    @Test
    @DisplayName("UTC_ORD_004 [Abnormal]: Phiên bản đơn đã cũ bị từ chối 409")
    void staleVersionIsRefused() {
        assertRefused(new WithdrawRxOrderRequest("Lý do", 3), ErrorCode.STALE_DATA, 409);
    }

    private void assertRefused(WithdrawRxOrderRequest request, ErrorCode expected, int httpStatus) {
        assertThatThrownBy(() -> service.withdrawReturnedOrder(ORDER, request))
                .isInstanceOfSatisfying(AppException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(expected);
                    assertThat(error.getErrorCode().getStatus().value()).isEqualTo(httpStatus);
                });
        assertThat(order.getCloseReason()).isNull();
        verify(get(OrderStatusHistoryRepository.class), never()).save(any());
    }

    @SuppressWarnings("unchecked")
    private void inScope(boolean visible) {
        when(get(RxOrderRepository.class).findOne(any(Specification.class)))
                .thenReturn(visible ? Optional.of(order) : Optional.empty());
    }

    private void signIn(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(USER).username("u").dealerId("SALES".equals(role) ? null : 7L)
                .branchId("BRANCH".equals(role) ? 3L : null).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private static OrderStatus status(OrderStatusCode code) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).name(code.name()).build();
    }

    private <T> T get(Class<T> type) {
        return type.cast(mocks.computeIfAbsent(type, key -> mock(key)));
    }

    private <T> T create(Class<T> type) throws Exception {
        var constructor = type.getDeclaredConstructors()[0];
        Object[] arguments = Arrays.stream(constructor.getParameterTypes()).map(this::get).toArray();
        return type.cast(constructor.newInstance(arguments));
    }
}
