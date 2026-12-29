package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.request.order.WithdrawRxOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.impl.OrderOperationServiceImpl;
import vn.ipoms.service.order.impl.OrderStateMachineServiceImpl;
import vn.ipoms.service.order.impl.RxOrderServiceImpl;

/**
 * UC-CS-14 step 8.1 and 1.1: a chargeable "-BH" warranty order that came back Returned (Director rejected the discount,
 * or CS accepted a recall) belongs to CS. CS withdraws it with a reason; the request stays Chargeable, so CS can create
 * the next warranty order "-BH2". Dealer, Branch and Sales neither resubmit nor withdraw it; ordinary orders keep their
 * flow (UC-DE-13) and CS cannot withdraw them.
 */
class ReturnedWarrantyOrderTest {
    private static final long ORDER = 31L;
    private static final long ORIGINAL_ORDER = 30L;
    private static final long CLAIM = 5L;
    private static final long LENS = 8L;
    private static final long USER = 9L;
    private static final String ORIGINAL_CODE = "DLR-1-2612-001";

    private final Map<Class<?>, Object> mocks = new HashMap<>();
    private RxOrderServiceImpl service;
    private Dealer dealer;
    private WarrantyRequest claim;
    private RxOrder order;

    @BeforeEach
    void setUp() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        // The real state machine and order operations, every other dependency is a mock.
        mocks.put(OrderStateMachineService.class, create(OrderStateMachineServiceImpl.class));
        mocks.put(OrderOperationService.class, create(OrderOperationServiceImpl.class));
        service = RxOrderServiceTestFactory.create(RxOrderServiceImpl.class, this::get);

        dealer = Dealer.builder().id(7L).dealerCode("DLR-1").name("Dealer").taxCode("0100000000")
                .status(DealerStatus.ACTIVE).defaultDiscountPct(BigDecimal.TEN)
                .creditLimit(new BigDecimal("100000000")).build();
        claim = chargeableClaim();
        order = returnedOrder(ORIGINAL_CODE + "-BH", claim);

        when(get(OrderStatusRepository.class).findByCode(anyString()))
                .thenAnswer(call -> Optional.of(status(OrderStatusCode.valueOf(call.getArgument(0)))));
        when(get(OrderStatusRepository.class).findById(OrderStatusCode.PENDING.getId()))
                .thenReturn(Optional.of(status(OrderStatusCode.PENDING)));
        when(get(UserRepository.class).findById(USER))
                .thenReturn(Optional.of(User.builder().id(USER).username("u").build()));
        when(get(UserRepository.class).findActiveRecipientsByRoleCode("CS"))
                .thenReturn(List.of(User.builder().id(5L).email("cs@example.com").build()));
        when(get(DealerRepository.class).findByIdForUpdate(dealer.getId())).thenReturn(Optional.of(dealer));
        when(get(LensProductRepository.class).findByIdAndStatus(LENS, LensProductStatus.ACTIVE))
                .thenReturn(Optional.of(claim.getOrderItem().getLensProduct()));
        allowWarrantyOrderSubmission();
        signIn("CS");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("CS rút đơn -BH bị Giám đốc trả về: đơn Cancelled, yêu cầu vẫn Chargeable, tạo được -BH2")
    void csWithdrawsAReturnedWarrantyOrderAndCreatesTheNextOne() {
        service.withdrawReturnedOrder(ORDER, new WithdrawRxOrderRequest("  Đại lý không nhận giá mới  ", 4));

        assertThat(order.getOrderStatus().getCode()).isEqualTo("CANCELLED");
        assertThat(order.getCloseReason()).isEqualTo("Đại lý không nhận giá mới");
        assertThat(claim.getRequestStatus()).isEqualTo(WarrantyRequestStatus.ACCEPTED);
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CHARGEABLE);
        ArgumentCaptor<OrderStatusHistory> history = ArgumentCaptor.forClass(OrderStatusHistory.class);
        verify(get(OrderStatusHistoryRepository.class)).save(history.capture());
        assertThat(history.getValue().getFromStatus().getCode()).isEqualTo("RETURNED");
        assertThat(history.getValue().getToStatus().getCode()).isEqualTo("CANCELLED");
        // CS withdrew it itself: no "the entrant withdrew the order" mail to CS.
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(get(EmailService.class), never()).send(any(), any(), any(), anyBoolean());

        service.submitWarrantyOrder(CLAIM, new CreateWarrantyOrderRequest(
                DiscountInput.PERCENT, BigDecimal.ZERO, null, false, null, false));

        ArgumentCaptor<RxOrder> saved = ArgumentCaptor.forClass(RxOrder.class);
        // Saved twice: the withdrawn "-BH" (state machine), then the new warranty order.
        verify(get(RxOrderRepository.class), times(2)).save(saved.capture());
        assertThat(saved.getValue()).isNotSameAs(order);
        assertThat(saved.getValue().getOrderCode()).isEqualTo(ORIGINAL_CODE + "-BH2");
        assertThat(saved.getValue().getWarrantyRequest()).isSameAs(claim);
        assertThat(saved.getValue().getOrderStatus().getCode()).isEqualTo("PENDING");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEALER", "BRANCH", "SALES"})
    @DisplayName("Dealer, Branch, Sales không gửi lại, không rút được đơn -BH: 403, đơn không đổi")
    void entrantRolesCannotTouchAWarrantyOrder(String role) {
        signIn(role);

        assertForbidden(() -> service.resubmitReturnedOrder(ORDER, resubmission()));
        assertForbidden(() -> service.withdrawReturnedOrder(ORDER, new WithdrawRxOrderRequest("Lý do", 4)));

        assertUnchanged(ORIGINAL_CODE + "-BH");
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CHARGEABLE);
    }

    @Test
    @DisplayName("CS không rút được đơn thường bị trả về: 403, đơn không đổi")
    void csCannotWithdrawAnOrdinaryOrder() {
        order = returnedOrder(ORIGINAL_CODE, null);

        assertForbidden(() -> service.withdrawReturnedOrder(ORDER, new WithdrawRxOrderRequest("Lý do", 4)));

        assertUnchanged(ORIGINAL_CODE);
    }

    @Test
    @DisplayName("Đơn thường bị trả về: Dealer vẫn rút được như trước")
    void dealerStillWithdrawsAnOrdinaryOrder() {
        order = returnedOrder(ORIGINAL_CODE, null);
        signIn("DEALER");

        service.withdrawReturnedOrder(ORDER, new WithdrawRxOrderRequest("Khách đổi ý", 4));

        assertThat(order.getOrderStatus().getCode()).isEqualTo("CANCELLED");
    }

    private void assertForbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, error -> {
            assertThat(error.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
            assertThat(error.getErrorCode().getStatus().value()).isEqualTo(403);
        });
    }

    private void assertUnchanged(String code) {
        assertThat(order.getOrderStatus().getCode()).isEqualTo("RETURNED");
        assertThat(order.getOrderCode()).isEqualTo(code);
        assertThat(order.getCloseReason()).isNull();
        assertThat(order.getDiscountPct()).isEqualByComparingTo("40");
        assertThat(order.getItems()).hasSize(1);
        verify(get(OrderStatusHistoryRepository.class), never()).save(any());
        verify(get(RxOrderRepository.class), never()).save(any());
    }

    private WarrantyRequest chargeableClaim() {
        RxOrder original = RxOrder.builder().id(ORIGINAL_ORDER).orderCode(ORIGINAL_CODE).dealer(dealer).build();
        LensProduct lens = LensProduct.builder().id(LENS)
                .lensType(LensType.builder().id(1L).code("SV").build())
                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.56")).build())
                .retailPricePiece(new BigDecimal("500000")).retailPricePair(new BigDecimal("1000000")).build();
        OrderItem item = OrderItem.builder().id(61L).rxOrder(original).lensProduct(lens).quantity(1)
                .pairType(PairType.PAIR).build();
        item.addEye(OrderEye.builder().side(EyeSide.R).sph(BigDecimal.ZERO).cyl(BigDecimal.ZERO).build());
        item.addEye(OrderEye.builder().side(EyeSide.L).sph(BigDecimal.ZERO).cyl(BigDecimal.ZERO).build());
        return WarrantyRequest.builder().id(CLAIM).orderItem(item).eye(WarrantyEye.R)
                .requestStatus(WarrantyRequestStatus.ACCEPTED).processingStatus(WarrantyProcessingStatus.CHARGEABLE)
                .warrantyResult(WarrantyResult.CHARGEABLE).build();
    }

    @SuppressWarnings("unchecked")
    private RxOrder returnedOrder(String code, WarrantyRequest warrantyRequest) {
        RxOrder returned = RxOrder.builder().id(ORDER).orderCode(code).version(4).dealer(dealer)
                .orderStatus(status(OrderStatusCode.RETURNED)).warrantyRequest(warrantyRequest)
                .discountInput(DiscountInput.PERCENT).discountPct(new BigDecimal("40")).retailTotal(BigDecimal.ZERO)
                .totalAmount(BigDecimal.ZERO).discountAmount(BigDecimal.ZERO).items(new ArrayList<>()).build();
        returned.getItems().add(OrderItem.builder().id(71L).rxOrder(returned).quantity(1)
                .lensProduct(claim.getOrderItem().getLensProduct()).pairType(PairType.SINGLE).build());
        when(get(RxOrderRepository.class).findByIdAndDeletedFalseForUpdate(ORDER)).thenReturn(Optional.of(returned));
        when(get(RxOrderRepository.class).findByIdAndDeletedFalse(ORDER)).thenReturn(Optional.of(returned));
        when(get(RxOrderRepository.class).findOne(any(Specification.class))).thenReturn(Optional.of(returned));
        return returned;
    }

    /** What a submission reads: the claim, its original order, the earlier "-BH" codes, credit and parameters. */
    private void allowWarrantyOrderSubmission() {
        RxOrder original = claim.getOrderItem().getRxOrder();
        when(get(WarrantyRequestRepository.class).findByIdForUpdate(CLAIM)).thenReturn(Optional.of(claim));
        when(get(RxOrderRepository.class).findByIdAndDeletedFalseForUpdate(ORIGINAL_ORDER))
                .thenReturn(Optional.of(original));
        when(get(RxOrderRepository.class).findByWarrantyRequestIdForUpdate(CLAIM)).thenReturn(List.of(order));
        when(get(RxOrderRepository.class).findWarrantyOrderCodesByOriginalOrderId(ORIGINAL_ORDER))
                .thenReturn(List.of(ORIGINAL_CODE + "-BH"));
        when(get(CreditCalculationService.class).calculate(dealer.getId(), false))
                .thenReturn(CreditStatusResponse.builder().currentDebt(BigDecimal.ZERO).openOrders(BigDecimal.ZERO)
                        .prepayment(BigDecimal.ZERO).overdueAmount(BigDecimal.ZERO).build());
        when(get(SystemParameterRepository.class).findByParamKey(anyString()))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("80").build()));
    }

    private static ResubmitRxOrderRequest resubmission() {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(EyeSide.R);
        eye.setQuantity(1);
        eye.setSph(BigDecimal.ZERO);
        eye.setCyl(BigDecimal.ZERO);
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(LENS);
        line.setEyes(List.of(eye));
        ResubmitRxOrderRequest request = new ResubmitRxOrderRequest();
        request.setVersion(4);
        request.setItems(List.of(line));
        request.setDiscountPct(BigDecimal.ZERO);
        return request;
    }

    private void signIn(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        boolean dealerSide = "DEALER".equals(role) || "BRANCH".equals(role);
        var principal = UserPrincipal.builder().id(USER).username("u").dealerId(dealerSide ? 7L : null)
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
