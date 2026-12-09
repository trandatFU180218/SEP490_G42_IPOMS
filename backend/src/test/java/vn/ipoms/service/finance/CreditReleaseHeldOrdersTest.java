package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository.OrderAllocationTotal;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.impl.CreditCalculationServiceImpl;

/**
 * GBR-AC-16: held orders are released oldest first while credit used stays strictly below the
 * limit. Data: limit 10M, one delivered order of 6M; the confirmed payment is modelled as the
 * amount already allocated to that order.
 */
@ExtendWith(MockitoExtension.class)
class CreditReleaseHeldOrdersTest {
    private static final long DEALER_ID = 7L;
    private static final long DELIVERED_ID = 11L;

    @Mock private DealerRepository dealerRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private PaymentRequestRepository paymentRequestRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private CreditRequestRepository creditRequestRepository;

    @InjectMocks private CreditCalculationServiceImpl service;

    private final Dealer dealer = Dealer.builder().id(DEALER_ID).creditLimit(amount(10_000_000)).build();

    @Test
    void paymentOfThreeMillionReleasesBothHeldOrders() {
        RxOrder older = held(21L, "RX-OLD", 2_000_000, 3);
        RxOrder newer = held(22L, "RX-NEW", 3_000_000, 1);
        givenDebtAfterPayment(3_000_000, older, newer);

        var released = service.releaseHeldOrders(DEALER_ID);

        // 3 + 2 = 5 < 10, then 5 + 3 = 8 < 10
        assertThat(released).extracting(RxOrder::getOrderCode).containsExactly("RX-OLD", "RX-NEW");
        assertThat(older.isHoldCredit()).isFalse();
        assertThat(newer.isHoldCredit()).isFalse();
    }

    @Test
    void paymentOfHalfAMillionReleasesOnlyTheOlderOrderThenStops() {
        RxOrder older = held(21L, "RX-OLD", 2_000_000, 3);
        RxOrder newer = held(22L, "RX-NEW", 3_000_000, 1);
        givenDebtAfterPayment(500_000, older, newer);

        var released = service.releaseHeldOrders(DEALER_ID);

        // 5.5 + 2 = 7.5 < 10 releases; 7.5 + 3 = 10.5 is not < 10, stop
        assertThat(released).extracting(RxOrder::getOrderCode).containsExactly("RX-OLD");
        assertThat(older.isHoldCredit()).isFalse();
        assertThat(newer.isHoldCredit()).isTrue();
    }

    @Test
    void oldestOrderThatDoesNotFitBlocksSmallerLaterOrders() {
        RxOrder older = held(21L, "RX-OLD", 4_000_000, 3);
        RxOrder newer = held(22L, "RX-NEW", 1_000_000, 1);
        // debt 6M: 6 + 4 = 10 is not < 10 (strict); 6 + 1 would fit but must wait
        givenDebtAfterPayment(0, older, newer);

        var released = service.releaseHeldOrders(DEALER_ID);

        assertThat(released).isEmpty();
        assertThat(older.isHoldCredit()).isTrue();
        assertThat(newer.isHoldCredit()).isTrue();
        verify(rxOrderRepository, never()).save(any());
    }

    @Test
    void orderAlsoHeldForDiscountKeepsTheDiscountHoldAndStaysPending() {
        RxOrder order = held(21L, "RX-OLD", 2_000_000, 3);
        order.setHoldDiscount(true);
        givenDebtAfterPayment(3_000_000, order);

        service.releaseHeldOrders(DEALER_ID);

        // Still held for the Director, so not in the CS queue (filters on both flags, GBR-CM-20).
        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isTrue();
        assertThat(order.isHoldCredit() || order.isHoldDiscount()).isTrue();
        assertThat(order.getOrderStatus().getCode()).isEqualTo("PENDING");
    }

    @Test
    void pendingReleaseRequestOfAReleasedOrderIsClosedBySystem() {
        RxOrder order = held(21L, "RX-OLD", 2_000_000, 3);
        CreditRequest request = CreditRequest.builder().id(41L).rxOrder(order)
                .requestType(CreditRequestType.RELEASE_HELD_ORDER).status(ApprovalStatus.PENDING).build();
        givenDebtAfterPayment(3_000_000, order);
        when(creditRequestRepository.findFirstByRxOrderIdAndStatus(21L, ApprovalStatus.PENDING))
                .thenReturn(Optional.of(request));

        service.releaseHeldOrders(DEALER_ID);

        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertThat(request.getDecidedBy()).isNull();
        assertThat(request.getDecidedAt()).isNotNull();
        assertThat(request.getDecisionNote()).isEqualTo("Auto-released: back within the credit limit");
        verify(creditRequestRepository).save(request);
    }

    @Test
    void noHeldOrdersSkipsTheCalculation() {
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));

        assertThat(service.releaseHeldOrders(DEALER_ID)).isEmpty();
        verify(dealerRepository, never()).findById(any());
    }

    /** Debt after payment = 6M - paid; held orders are also open orders of the dealer. */
    private void givenDebtAfterPayment(long paid, RxOrder... heldOrders) {
        RxOrder delivered = RxOrder.builder().id(DELIVERED_ID).orderCode("RX-DLV")
                .totalAmount(amount(6_000_000)).deliveredDate(LocalDate.now().minusDays(5).atStartOfDay())
                .orderStatus(status("ON_DELIVERING")).build();
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(dealerRepository.findById(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(rxOrderRepository
                .findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(
                        DEALER_ID))
                .thenReturn(List.of(heldOrders));
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(DEALER_ID))
                .thenReturn(List.of(delivered));
        when(rxOrderRepository.findOpenOrdersForCredit(eq(DEALER_ID), anyCollection()))
                .thenReturn(List.of(heldOrders));
        OrderAllocationTotal allocated = mock(OrderAllocationTotal.class);
        when(allocated.getOrderId()).thenReturn(DELIVERED_ID);
        when(allocated.getAmount()).thenReturn(amount(paid));
        when(paymentAllocationRepository.sumConfirmedByOrderIds(List.of(DELIVERED_ID)))
                .thenReturn(List.of(allocated));
    }

    private RxOrder held(Long id, String code, long total, int submittedDaysAgo) {
        return RxOrder.builder().id(id).orderCode(code).totalAmount(amount(total))
                .submittedAt(LocalDateTime.now().minusDays(submittedDaysAgo))
                .holdCredit(true).orderStatus(status("PENDING")).build();
    }

    private OrderStatus status(String code) {
        return OrderStatus.builder().id(2L).code(code).name(code).build();
    }

    private BigDecimal amount(long value) {
        return BigDecimal.valueOf(value);
    }
}
