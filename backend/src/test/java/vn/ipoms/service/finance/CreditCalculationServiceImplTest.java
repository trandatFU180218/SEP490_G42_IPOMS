package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.dealer.CreditStatusResponse.CreditStatus;
import vn.ipoms.dto.response.dealer.CreditStatusResponse.DeliveredOrder;
import vn.ipoms.dto.response.dealer.CreditStatusResponse.OpenOrder;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository.OrderAllocationTotal;
import vn.ipoms.repository.finance.PaymentAllocationRepository.PaymentAllocationTotal;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository.DealerRequestedAmount;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.impl.CreditCalculationServiceImpl;
import vn.ipoms.util.DateTimeUtils;

/** Unit tests of CreditCalculationServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class CreditCalculationServiceImplTest {

    private static final Long DEALER_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 10, 0);

    @Mock private DealerRepository dealerRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private PaymentRequestRepository paymentRequestRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private SystemParameterRepository systemParameterRepository;

    @Mock private CreditRequestRepository creditRequestRepository;

    @InjectMocks private CreditCalculationServiceImpl service;

    private MockedStatic<DateTimeUtils> clock;

    @BeforeEach
    void setUp() {
        lenient().when(dealerRepository.findById(DEALER_ID)).thenReturn(Optional.of(dealer(DEALER_ID)));
        lenient().when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer(DEALER_ID)));
    }

    @AfterEach
    void tearDown() {
        if (clock != null) {
            clock.close();
        }
    }

    // ---------- calculate ----------

    @Test
    @DisplayName("UTC001 calculate: one delivered order that is not paid")
    void countsADeliveredOrderAsDebt() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-11-10"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.currentDebt()).isEqualByComparingTo("1000000");
        assertThat(credit.openOrders()).isZero();
        assertThat(credit.creditUsed()).isEqualByComparingTo("1000000");
        assertThat(credit.availableCredit()).isEqualByComparingTo("4000000");
        assertThat(credit.status()).isEqualTo(CreditStatus.NORMAL);
        assertThat(credit.breakdown()).isNull();
    }

    @Test
    @DisplayName("UTC002 calculate: 90% of the credit limit is used")
    void warnsNearTheLimit() {
        fixClock();
        delivered(deliveredOrder(1, 4_500_000, "2026-11-10"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.creditUsed()).isEqualByComparingTo("4500000");
        assertThat(credit.status()).isEqualTo(CreditStatus.NEAR_LIMIT);
    }

    @Test
    @DisplayName("UTC003 calculate: open orders in every status")
    void countsOnlyOpenOrders() {
        fixClock();
        RxOrder held = openOrder(2, 300_000, "PENDING");
        held.setHoldCredit(true);
        open(openOrder(1, 800_000, "PENDING"), held, openOrder(3, 200_000, "RETURNED"),
                openOrder(4, 100_000, "CANCELLED"), openOrder(5, 50_000, "DRAFT"));

        assertThat(service.calculate(DEALER_ID, false).openOrders()).isEqualByComparingTo("800000");
    }

    @Test
    @DisplayName("UTC004 calculate: delivered order paid in part")
    void subtractsTheAllocatedAmount() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-11-10"));
        allocatedToOrder(1, 300_000);

        assertThat(service.calculate(DEALER_ID, false).currentDebt()).isEqualByComparingTo("700000");
    }

    @Test
    @DisplayName("UTC005 calculate: old delivered order paid in full")
    void ignoresAPaidOrder() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-09-01"));
        allocatedToOrder(1, 1_000_000);

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.currentDebt()).isZero();
        assertThat(credit.overdueCount()).isZero();
    }

    @Test
    @DisplayName("UTC006 calculate: confirmed payment with an amount that is not allocated")
    void subtractsThePrepayment() {
        fixClock();
        delivered(deliveredOrder(1, 2_000_000, "2026-11-10"));
        allocatedToOrder(1, 1_000_000);
        open(openOrder(2, 800_000, "PENDING"));
        paid(1_500_000);
        allocatedFromPayment(1_000_000);

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.prepayment()).isEqualByComparingTo("500000");
        assertThat(credit.creditUsed()).isEqualByComparingTo("1300000");
    }

    @Test
    @DisplayName("UTC007 calculate: order due yesterday")
    void countsAnOverdueOrder() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-10-16"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, true);

        assertThat(credit.overdueCount()).isEqualTo(1);
        assertThat(credit.overdueAmount()).isEqualByComparingTo("1000000");
        assertThat(credit.breakdown().orders().get(0).overdueDays()).isEqualTo(1);
        assertThat(credit.breakdown().orders().get(0).dueSoon()).isFalse();
    }

    @Test
    @DisplayName("UTC008 calculate: order due today")
    void anOrderDueTodayIsDueSoon() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-10-17"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, true);

        assertThat(credit.overdueCount()).isZero();
        assertThat(credit.breakdown().orders().get(0).overdueDays()).isZero();
        assertThat(credit.breakdown().orders().get(0).dueSoon()).isTrue();
    }

    @Test
    @DisplayName("UTC009 calculate: orders due in 5 and in 6 days")
    void countsOrdersDueWithinFiveDays() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-10-22"), deliveredOrder(2, 1_000_000, "2026-10-23"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.dueSoonCount()).isEqualTo(1);
        assertThat(credit.dueSoonAmount()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("UTC010 calculate: order without and with its own payment term")
    void usesThePaymentTermOfTheOrder() {
        fixClock();
        RxOrder ownTerm = deliveredOrder(2, 1_000_000, "2026-10-10");
        ownTerm.setPaymentTermDays(10);
        delivered(deliveredOrder(1, 1_000_000, "2026-10-10"), ownTerm);

        CreditStatusResponse credit = service.calculate(DEALER_ID, true);

        assertThat(credit.breakdown().orders()).extracting(DeliveredOrder::dueDate)
                .containsExactly(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 10, 20));
    }

    @Test
    @DisplayName("UTC011 calculate: parameters that are not numbers")
    void usesDefaultsForInvalidParameters() {
        fixClock();
        when(systemParameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(Optional.of(parameter("abc")));
        when(systemParameterRepository.findByParamKey("DUE_SOON_PAYMENT_DAYS")).thenReturn(Optional.empty());
        when(systemParameterRepository.findByParamKey("CREDIT_WARNING_PERCENT"))
                .thenReturn(Optional.of(parameter("abc")));
        delivered(deliveredOrder(1, 4_000_000, "2026-10-10"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, true);

        assertThat(credit.breakdown().orders().get(0).dueDate()).isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(credit.status()).isEqualTo(CreditStatus.NEAR_LIMIT);
    }

    @Test
    @DisplayName("UTC012 calculate: dealer does not exist")
    void refusesAnUnknownDealer() {
        assertNotFound(() -> service.calculate(99L, false));
        verifyNoInteractions(rxOrderRepository);
    }

    @Test
    @DisplayName("UTC013 calculate: the prepayment is higher than the debt")
    void creditUsedIsNeverNegative() {
        fixClock();
        delivered(deliveredOrder(1, 1_000_000, "2026-11-10"));
        paid(3_000_000);

        CreditStatusResponse credit = service.calculate(DEALER_ID, false);

        assertThat(credit.creditUsed()).isZero();
        assertThat(credit.availableCredit()).isEqualByComparingTo("5000000");
    }

    @Test
    @DisplayName("UTC014 calculate: breakdown with orders, open orders and payments")
    void returnsTheBreakdown() {
        fixClock();
        Branch branch = Branch.builder().name("Sao Mai Branch 1").build();
        RxOrder delivered = deliveredOrder(1, 1_000_000, "2026-11-10");
        delivered.setBranch(branch);
        RxOrder open = openOrder(3, 800_000, "PENDING");
        open.setBranch(branch);
        delivered(delivered, deliveredOrder(2, 1_000_000, "2026-11-10"));
        open(open, openOrder(4, 200_000, "RECEIVED"));
        PaymentRequest payment = paid(300_000);
        allocatedFromPayment(300_000);
        when(paymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc(List.of(21L))).thenReturn(List.of(
                PaymentAllocation.builder().paymentRequest(payment).rxOrder(delivered).amount(amount(300_000))
                        .allocatedAt(NOW).build()));

        CreditStatusResponse.Breakdown breakdown = service.calculate(DEALER_ID, true).breakdown();

        assertThat(breakdown.orders()).extracting(DeliveredOrder::orderCode).containsExactly("RX-1", "RX-2");
        assertThat(breakdown.orders()).extracting(DeliveredOrder::branchName)
                .containsExactly("Sao Mai Branch 1", null);
        assertThat(breakdown.openOrders()).extracting(OpenOrder::orderCode).containsExactly("RX-3", "RX-4");
        assertThat(breakdown.openOrders()).extracting(OpenOrder::branchName)
                .containsExactly("Sao Mai Branch 1", null);
        assertThat(breakdown.payments()).singleElement().satisfies(row -> {
            assertThat(row.requestCode()).isEqualTo("PR-2611-001");
            assertThat(row.unallocated()).isZero();
            assertThat(row.allocations()).containsExactly(
                    new CreditStatusResponse.Allocation(1L, "RX-1", amount(300_000), NOW));
        });
    }

    @Test
    @DisplayName("UTC015 calculate: open order with an unknown status")
    void skipsAnUnknownStatus() {
        fixClock();
        open(openOrder(1, 800_000, "LEGACY"));

        assertThat(service.calculate(DEALER_ID, false).openOrders()).isZero();
    }

    @Test
    @DisplayName("UTC016 calculate: open warranty order of 0 VND")
    void skipsAFreeWarrantyOrder() {
        fixClock();
        open(openOrder(1, 0, "PENDING"));

        CreditStatusResponse credit = service.calculate(DEALER_ID, true);

        assertThat(credit.openOrders()).isZero();
        assertThat(credit.breakdown().openOrders()).isEmpty();
    }

    // ---------- calculateSummaries ----------

    @Test
    @DisplayName("UTC017 calculateSummaries: no dealer id")
    void hasNoSummaryWithoutIds() {
        assertThat(service.calculateSummaries(List.of())).isEmpty();
        verifyNoInteractions(dealerRepository);
    }

    @Test
    @DisplayName("UTC018 calculateSummaries: two dealers")
    void summarizesEachDealer() {
        fixClock();
        Dealer first = dealer(1L);
        Dealer second = dealer(2L);
        List<Long> ids = List.of(1L, 2L);
        RxOrder firstOrder = deliveredOrder(1, 1_000_000, "2026-11-10");
        firstOrder.setDealer(first);
        RxOrder secondOrder = deliveredOrder(2, 4_000_000, "2026-11-10");
        secondOrder.setDealer(second);
        RxOrder secondOpen = openOrder(3, 800_000, "PENDING");
        secondOpen.setDealer(second);
        PaymentRequest payment = PaymentRequest.builder().id(21L).dealer(second).actualAmount(amount(300_000)).build();
        DealerRequestedAmount pending = mock(DealerRequestedAmount.class);
        when(pending.getDealerId()).thenReturn(1L);
        when(pending.getAmount()).thenReturn(amount(200_000));
        when(dealerRepository.findAllById(ids)).thenReturn(List.of(first, second));
        when(rxOrderRepository
                .findByDealerIdInAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(ids))
                .thenReturn(List.of(firstOrder, secondOrder));
        when(rxOrderRepository.findOpenOrdersForCreditIn(any(), anyCollection())).thenReturn(List.of(secondOpen));
        when(paymentRequestRepository.findByDealerIdInAndStatusOrderByReceivedDateAscIdAsc(
                ids, PaymentRequestStatus.CONFIRMED)).thenReturn(List.of(payment));
        when(paymentRequestRepository.sumRequestedAmountByDealerIds(any(), anyCollection()))
                .thenReturn(List.of(pending));

        Map<Long, CreditStatusResponse> summaries = service.calculateSummaries(ids);

        assertThat(summaries).containsOnlyKeys(1L, 2L);
        assertThat(summaries.get(1L).creditUsed()).isEqualByComparingTo("1000000");
        assertThat(summaries.get(1L).status()).isEqualTo(CreditStatus.NORMAL);
        assertThat(summaries.get(1L).pendingPayments()).isEqualByComparingTo("200000");
        assertThat(summaries.get(2L).creditUsed()).isEqualByComparingTo("4500000");
        assertThat(summaries.get(2L).status()).isEqualTo(CreditStatus.NEAR_LIMIT);
        assertThat(summaries.get(2L).pendingPayments()).isZero();
    }

    @Test
    @DisplayName("UTC019 calculateSummaries: no dealer is found")
    void hasNoSummaryOfUnknownDealers() {
        when(dealerRepository.findAllById(List.of(99L))).thenReturn(List.of());

        assertThat(service.calculateSummaries(List.of(99L))).isEmpty();
        verifyNoInteractions(rxOrderRepository);
    }

    // ---------- releaseHeldOrders ----------

    @Test
    @DisplayName("UTC020 releaseHeldOrders: both held orders fit in the limit")
    void releasesEveryOrderThatFits() {
        RxOrder older = heldOrder(2, 1_000_000);
        RxOrder newer = heldOrder(3, 1_500_000);
        heldWithDebt(2_000_000, older, newer);

        assertThat(service.releaseHeldOrders(DEALER_ID)).containsExactly(older, newer);

        assertThat(older.isHoldCredit()).isFalse();
        assertThat(newer.isHoldCredit()).isFalse();
        verify(rxOrderRepository).save(older);
        verify(rxOrderRepository).save(newer);
    }

    @Test
    @DisplayName("UTC021 releaseHeldOrders: only the older order fits in the limit")
    void stopsAtTheFirstOrderThatDoesNotFit() {
        RxOrder older = heldOrder(2, 1_000_000);
        RxOrder newer = heldOrder(3, 2_500_000);
        heldWithDebt(2_000_000, older, newer);

        assertThat(service.releaseHeldOrders(DEALER_ID)).containsExactly(older);

        assertThat(newer.isHoldCredit()).isTrue();
        verify(rxOrderRepository, never()).save(newer);
    }

    @Test
    @DisplayName("UTC022 releaseHeldOrders: the older order reaches the limit exactly")
    void keepsAnOrderThatReachesTheLimit() {
        RxOrder older = heldOrder(2, 3_000_000);
        RxOrder newer = heldOrder(3, 500_000);
        heldWithDebt(2_000_000, older, newer);

        assertThat(service.releaseHeldOrders(DEALER_ID)).isEmpty();

        assertThat(older.isHoldCredit()).isTrue();
        assertThat(newer.isHoldCredit()).isTrue();
        verify(rxOrderRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC023 releaseHeldOrders: the order is also on discount hold")
    void keepsTheDiscountHold() {
        RxOrder order = heldOrder(2, 1_000_000);
        order.setHoldDiscount(true);
        heldWithDebt(2_000_000, order);

        assertThat(service.releaseHeldOrders(DEALER_ID)).containsExactly(order);

        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isTrue();
        assertThat(order.getOrderStatus().getCode()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("UTC024 releaseHeldOrders: the order has a pending release request")
    void closesThePendingReleaseRequest() {
        CreditRequest request = pendingRequest(CreditRequestType.RELEASE_HELD_ORDER);
        heldWithDebt(2_000_000, heldOrder(2, 1_000_000));

        service.releaseHeldOrders(DEALER_ID);

        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertThat(request.getDecidedBy()).isNull();
        assertThat(request.getDecidedAt()).isEqualTo(NOW);
        assertThat(request.getDecisionNote()).isEqualTo("Auto-released: back within the credit limit");
        verify(creditRequestRepository).save(request);
    }

    @Test
    @DisplayName("UTC025 releaseHeldOrders: the pending request has another type")
    void keepsARequestOfAnotherType() {
        CreditRequest request = pendingRequest(CreditRequestType.RAISE_LIMIT);
        heldWithDebt(2_000_000, heldOrder(2, 1_000_000));

        service.releaseHeldOrders(DEALER_ID);

        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        verify(creditRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC026 releaseHeldOrders: no order is on credit hold")
    void releasesNothingWithoutHeldOrders() {
        assertThat(service.releaseHeldOrders(DEALER_ID)).isEmpty();
        verify(dealerRepository, never()).findById(any());
    }

    @Test
    @DisplayName("UTC027 releaseHeldOrders: dealer does not exist")
    void refusesToReleaseForAnUnknownDealer() {
        assertNotFound(() -> service.releaseHeldOrders(99L));
        verifyNoInteractions(rxOrderRepository);
    }

    @Test
    @DisplayName("UTC028 releaseHeldOrders: returned order and unknown status before a pending order")
    void skipsOrdersThatAreNotOpen() {
        RxOrder returned = heldOrder(2, 1_000_000);
        returned.getOrderStatus().setCode("RETURNED");
        RxOrder unknown = heldOrder(3, 1_000_000);
        unknown.getOrderStatus().setCode("LEGACY");
        RxOrder pending = heldOrder(4, 1_000_000);
        heldWithDebt(2_000_000, returned, unknown, pending);

        assertThat(service.releaseHeldOrders(DEALER_ID)).containsExactly(pending);

        assertThat(returned.isHoldCredit()).isTrue();
        assertThat(unknown.isHoldCredit()).isTrue();
    }

    // ---------- fixtures ----------

    private void fixClock() {
        clock = mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);
        clock.when(DateTimeUtils::today).thenReturn(NOW.toLocalDate());
    }

    private static Dealer dealer(Long id) {
        return Dealer.builder().id(id).dealerCode("4100" + id).creditLimit(BigDecimal.valueOf(5_000_000)).build();
    }

    private static RxOrder deliveredOrder(long id, long total, String deliveredDate) {
        return RxOrder.builder().id(id).orderCode("RX-" + id).totalAmount(BigDecimal.valueOf(total))
                .deliveredDate(LocalDate.parse(deliveredDate).atStartOfDay()).build();
    }

    private static RxOrder openOrder(long id, long total, String status) {
        return RxOrder.builder().id(id).orderCode("RX-" + id).totalAmount(BigDecimal.valueOf(total))
                .orderStatus(OrderStatus.builder().code(status).build()).build();
    }

    private static RxOrder heldOrder(long id, long total) {
        RxOrder order = openOrder(id, total, "PENDING");
        order.setHoldCredit(true);
        return order;
    }

    private void delivered(RxOrder... orders) {
        when(rxOrderRepository
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(DEALER_ID))
                .thenReturn(List.of(orders));
    }

    private void open(RxOrder... orders) {
        when(rxOrderRepository.findOpenOrdersForCredit(any(), anyCollection())).thenReturn(List.of(orders));
    }

    private void heldWithDebt(long debt, RxOrder... heldOrders) {
        fixClock();
        delivered(deliveredOrder(1, debt, "2026-11-10"));
        when(rxOrderRepository
                .findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(
                        DEALER_ID)).thenReturn(List.of(heldOrders));
    }

    private PaymentRequest paid(long actualAmount) {
        PaymentRequest payment = PaymentRequest.builder().id(21L).requestCode("PR-2611-001")
                .status(PaymentRequestStatus.CONFIRMED).actualAmount(amount(actualAmount))
                .receivedDate(LocalDate.of(2026, 11, 12)).build();
        when(paymentRequestRepository.findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(
                DEALER_ID, PaymentRequestStatus.CONFIRMED)).thenReturn(List.of(payment));
        return payment;
    }

    private void allocatedToOrder(long orderId, long allocated) {
        OrderAllocationTotal total = mock(OrderAllocationTotal.class);
        when(total.getOrderId()).thenReturn(orderId);
        when(total.getAmount()).thenReturn(amount(allocated));
        when(paymentAllocationRepository.sumConfirmedByOrderIds(List.of(orderId))).thenReturn(List.of(total));
    }

    private void allocatedFromPayment(long allocated) {
        PaymentAllocationTotal total = mock(PaymentAllocationTotal.class);
        when(total.getPaymentRequestId()).thenReturn(21L);
        when(total.getAmount()).thenReturn(amount(allocated));
        when(paymentAllocationRepository.sumByPaymentRequestIds(List.of(21L))).thenReturn(List.of(total));
    }

    private CreditRequest pendingRequest(CreditRequestType type) {
        CreditRequest request = CreditRequest.builder().id(80L).requestType(type)
                .status(ApprovalStatus.PENDING).build();
        when(creditRequestRepository.findFirstByRxOrderIdAndStatus(2L, ApprovalStatus.PENDING))
                .thenReturn(Optional.of(request));
        return request;
    }

    private static void assertNotFound(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, exception ->
                assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    // ---------- regression tests without a sheet case ----------

    @Test
    void keepsPrepaymentAndOverdueSeparateFromDebtAndCreditStatus() {
        Dealer dealer = Dealer.builder().id(7L).dealerCode("D007").name("Dealer")
                .creditLimit(amount(1_000)).build();
        RxOrder delivered = order(11L, "RX-11", 800, LocalDate.now().minusDays(20), null, false);
        RxOrder open = order(12L, "RX-12", 450, null, LocalDateTime.now().minusDays(2), false);
        RxOrder returned = order(13L, "RX-13", 300, null, LocalDateTime.now().minusDays(2), false);
        returned.setOrderStatus(OrderStatus.builder().id(3L).code("RETURNED").build());
        PaymentRequest payment = PaymentRequest.builder().id(21L).requestCode("PAY-21")
                .dealer(dealer).status(PaymentRequestStatus.CONFIRMED).actualAmount(amount(400))
                .receivedDate(LocalDate.now()).build();

        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(systemParameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(Optional.of(parameter("10")));
        when(systemParameterRepository.findByParamKey("CREDIT_WARNING_PERCENT"))
                .thenReturn(Optional.of(parameter("80")));
        when(systemParameterRepository.findByParamKey("DUE_SOON_PAYMENT_DAYS")).thenReturn(Optional.empty());
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(List.of(delivered));
        OrderAllocationTotal orderTotal = mock(OrderAllocationTotal.class);
        when(orderTotal.getOrderId()).thenReturn(11L);
        when(orderTotal.getAmount()).thenReturn(amount(300));
        when(paymentAllocationRepository.sumConfirmedByOrderIds(List.of(11L)))
                .thenReturn(List.of(orderTotal));
        when(paymentRequestRepository.findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(
                7L, PaymentRequestStatus.CONFIRMED)).thenReturn(List.of(payment));
        PaymentAllocationTotal paymentTotal = mock(PaymentAllocationTotal.class);
        when(paymentTotal.getPaymentRequestId()).thenReturn(21L);
        when(paymentTotal.getAmount()).thenReturn(amount(300));
        when(paymentAllocationRepository.sumByPaymentRequestIds(List.of(21L)))
                .thenReturn(List.of(paymentTotal));
        when(rxOrderRepository.findOpenOrdersForCredit(org.mockito.ArgumentMatchers.eq(7L), anyCollection()))
                .thenReturn(List.of(open, returned));
        when(paymentRequestRepository.sumRequestedAmount(7L, List.of(
                PaymentRequestStatus.WAITING_EVIDENCE, PaymentRequestStatus.EVIDENCE_SUBMITTED)))
                .thenReturn(amount(50));

        var result = service.calculate(7L, true);

        assertThat(result.currentDebt()).isEqualByComparingTo("500");
        assertThat(result.prepayment()).isEqualByComparingTo("100");
        assertThat(result.openOrders()).isEqualByComparingTo("450");
        assertThat(result.creditUsed()).isEqualByComparingTo("850");
        assertThat(result.availableCredit()).isEqualByComparingTo("150");
        assertThat(result.pendingPayments()).isEqualByComparingTo("50");
        assertThat(result.overdueCount()).isEqualTo(1);
        assertThat(result.status()).isEqualTo(vn.ipoms.dto.response.dealer.CreditStatusResponse.CreditStatus.NEAR_LIMIT);
        assertThat(result.breakdown().orders()).hasSize(1);
    }

    @Test
    void keepsDebtSummariesSeparateByDealer() {
        Dealer first = Dealer.builder().id(7L).creditLimit(amount(1_000)).build();
        Dealer second = Dealer.builder().id(8L).creditLimit(amount(2_000)).build();
        RxOrder firstOrder = order(11L, "RX-11", 800, LocalDate.of(2025, 1, 1), null, false);
        firstOrder.setDealer(first);
        RxOrder secondOrder = order(12L, "RX-12", 200, LocalDate.of(2025, 1, 1), null, false);
        secondOrder.setDealer(second);
        List<Long> dealerIds = List.of(7L, 8L);

        OrderAllocationTotal allocation = mock(OrderAllocationTotal.class);
        when(allocation.getOrderId()).thenReturn(11L);
        when(allocation.getAmount()).thenReturn(amount(300));
        when(dealerRepository.findAllById(dealerIds)).thenReturn(List.of(first, second));
        when(rxOrderRepository
                .findByDealerIdInAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(dealerIds))
                .thenReturn(List.of(firstOrder, secondOrder));
        when(paymentAllocationRepository.sumConfirmedByOrderIds(List.of(11L, 12L)))
                .thenReturn(List.of(allocation));

        var summaries = service.calculateSummaries(dealerIds);

        assertThat(summaries).containsOnlyKeys(7L, 8L);
        assertThat(summaries.get(7L).currentDebt()).isEqualByComparingTo("500");
        assertThat(summaries.get(8L).currentDebt()).isEqualByComparingTo("200");
        assertThat(summaries.get(7L).breakdown()).isNull();
        assertThat(summaries.get(8L).breakdown()).isNull();
    }

    private RxOrder order(Long id, String code, long amount, LocalDate delivered,
            LocalDateTime submitted, boolean holdCredit) {
        return RxOrder.builder().id(id).orderCode(code).totalAmount(amount(amount))
                .deliveredDate(delivered == null ? null : delivered.atStartOfDay())
                .submittedAt(submitted).holdCredit(holdCredit)
                .orderStatus(OrderStatus.builder().id(2L).code("PENDING").name("Pending").build())
                .build();
    }

    private SystemParameter parameter(String value) {
        return SystemParameter.builder().paramValue(value).build();
    }

    private BigDecimal amount(long value) {
        return BigDecimal.valueOf(value);
    }
}
