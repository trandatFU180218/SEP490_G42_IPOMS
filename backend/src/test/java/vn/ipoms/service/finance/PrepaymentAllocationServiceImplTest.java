package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.impl.PrepaymentAllocationServiceImpl;

/** Unit tests of PrepaymentAllocationServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class PrepaymentAllocationServiceImplTest {

    private static final Long DEALER_ID = 1L;
    private static final Long ORDER_ID = 1L;
    private static final LocalDateTime DELIVERED_AT = LocalDateTime.of(2026, 11, 16, 10, 0);

    @Mock private RxOrderRepository orderRepository;
    @Mock private PaymentRequestRepository paymentRepository;
    @Mock private PaymentAllocationRepository allocationRepository;
    @Mock private SystemParameterRepository parameterRepository;
    @InjectMocks private PrepaymentAllocationServiceImpl service;

    // ---------- onFirstDelivery ----------

    @Test
    @DisplayName("UTC001 onFirstDelivery: the dealer has a payment term")
    void savesTheDeliveryAndTheTermOfTheDealer() {
        RxOrder order = order(1_000_000, 45);

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        assertThat(order.getDeliveredDate()).isEqualTo(DELIVERED_AT);
        assertThat(order.getPaymentTermDays()).isEqualTo(45);
        verify(orderRepository).save(order);
        verifyNoInteractions(parameterRepository);
    }

    @Test
    @DisplayName("UTC002 onFirstDelivery: term from the system parameter")
    void usesTheDefaultTerm() {
        RxOrder order = order(1_000_000, null);
        defaultTerm("20");

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        assertThat(order.getPaymentTermDays()).isEqualTo(20);
    }

    @Test
    @DisplayName("UTC003 onFirstDelivery: the parameter is not a number")
    void usesThirtyDaysForAnInvalidParameter() {
        RxOrder order = order(1_000_000, null);
        defaultTerm("x");

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        assertThat(order.getPaymentTermDays()).isEqualTo(30);
    }

    @Test
    @DisplayName("UTC004 onFirstDelivery: the parameter does not exist")
    void usesThirtyDaysWithoutParameter() {
        RxOrder order = order(1_000_000, null);

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        assertThat(order.getPaymentTermDays()).isEqualTo(30);
    }

    @Test
    @DisplayName("UTC005 onFirstDelivery: the order was already delivered")
    void doesNothingForASecondDelivery() {
        RxOrder order = order(1_000_000, 45);
        LocalDateTime firstDelivery = DELIVERED_AT.minusDays(1);
        order.setDeliveredDate(firstDelivery);

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        assertThat(order.getDeliveredDate()).isEqualTo(firstDelivery);
        assertThat(order.getPaymentTermDays()).isNull();
        verify(orderRepository, never()).save(any());
        verifyNoInteractions(paymentRepository, allocationRepository);
    }

    @Test
    @DisplayName("UTC006 onFirstDelivery: the prepayment is lower than the order total")
    void allocatesTheWholePrepayment() {
        RxOrder order = order(1_000_000, 45);
        PaymentRequest payment = payments(300_000).get(0);

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        ArgumentCaptor<PaymentAllocation> saved = ArgumentCaptor.forClass(PaymentAllocation.class);
        verify(allocationRepository).save(saved.capture());
        assertThat(saved.getValue().getPaymentRequest()).isSameAs(payment);
        assertThat(saved.getValue().getRxOrder()).isSameAs(order);
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("300000");
    }

    @Test
    @DisplayName("UTC007 onFirstDelivery: three payments of 600,000 VND")
    void allocatesTheOldestPaymentsFirst() {
        order(1_000_000, 45);
        List<PaymentRequest> payments = payments(600_000, 600_000, 600_000);

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        ArgumentCaptor<PaymentAllocation> saved = ArgumentCaptor.forClass(PaymentAllocation.class);
        verify(allocationRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(PaymentAllocation::getPaymentRequest)
                .containsExactly(payments.get(0), payments.get(1));
        assertThat(saved.getAllValues()).extracting(PaymentAllocation::getAmount)
                .containsExactly(BigDecimal.valueOf(600_000), BigDecimal.valueOf(400_000));
    }

    @Test
    @DisplayName("UTC008 onFirstDelivery: the payment is already allocated in full")
    void skipsAnAllocatedPayment() {
        order(1_000_000, 45);
        payments(600_000);
        when(allocationRepository.sumByPaymentRequestId(1L)).thenReturn(BigDecimal.valueOf(600_000));

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        verify(allocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC009 onFirstDelivery: order total = 0")
    void allocatesNothingToAFreeOrder() {
        order(0, 45);
        when(paymentRepository.findConfirmedForAllocation(DEALER_ID)).thenReturn(List.of(
                PaymentRequest.builder().id(1L).actualAmount(BigDecimal.valueOf(600_000)).build()));

        service.onFirstDelivery(ORDER_ID, DELIVERED_AT);

        verify(allocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC010 onFirstDelivery: order does not exist")
    void refusesAnUnknownOrder() {
        assertThatThrownBy(() -> service.onFirstDelivery(99L, DELIVERED_AT))
                .isInstanceOfSatisfying(AppException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
        verifyNoInteractions(paymentRepository, allocationRepository);
    }

    // ---------- fixtures ----------

    private RxOrder order(long total, Integer dealerTerm) {
        RxOrder order = RxOrder.builder().id(ORDER_ID).totalAmount(BigDecimal.valueOf(total))
                .dealer(Dealer.builder().id(DEALER_ID).paymentTermDays(dealerTerm).build()).build();
        when(orderRepository.findByIdForFinanceUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        return order;
    }

    private void defaultTerm(String value) {
        when(parameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue(value).build()));
    }

    /** Confirmed payments 1, 2, ... of the dealer, without allocation. */
    private List<PaymentRequest> payments(long... actualAmounts) {
        long[] nextId = {1};
        List<PaymentRequest> payments = Arrays.stream(actualAmounts).mapToObj(actualAmount -> PaymentRequest.builder()
                .id(nextId[0]++).actualAmount(BigDecimal.valueOf(actualAmount)).build()).toList();
        when(paymentRepository.findConfirmedForAllocation(DEALER_ID)).thenReturn(payments);
        lenient().when(allocationRepository.sumByPaymentRequestId(any())).thenReturn(BigDecimal.ZERO);
        return payments;
    }

    // ---------- regression tests without a sheet case ----------

    @Test
    void firstDeliveryFreezesTermAndConsumesOldestPrepayment() {
        Dealer dealer=Dealer.builder().id(1L).paymentTermDays(45).build();
        RxOrder order=RxOrder.builder().id(9L).dealer(dealer).totalAmount(BigDecimal.valueOf(700)).build();
        PaymentRequest first=PaymentRequest.builder().id(11L).actualAmount(BigDecimal.valueOf(500)).build();
        PaymentRequest second=PaymentRequest.builder().id(12L).actualAmount(BigDecimal.valueOf(400)).build();
        when(orderRepository.findByIdForFinanceUpdate(9L)).thenReturn(Optional.of(order));
        when(paymentRepository.findConfirmedForAllocation(1L)).thenReturn(List.of(first,second));
        when(allocationRepository.sumByPaymentRequestId(11L)).thenReturn(BigDecimal.valueOf(100));
        when(allocationRepository.sumByPaymentRequestId(12L)).thenReturn(BigDecimal.ZERO);

        LocalDateTime deliveredAt=LocalDateTime.of(2026,11,19,10,30);
        service.onFirstDelivery(9L,deliveredAt);

        assertThat(order.getDeliveredDate()).isEqualTo(deliveredAt);
        assertThat(order.getPaymentTermDays()).isEqualTo(45);
        ArgumentCaptor<PaymentAllocation> captor=ArgumentCaptor.forClass(PaymentAllocation.class);
        verify(allocationRepository,org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(PaymentAllocation::getAmount)
                .containsExactly(BigDecimal.valueOf(400),BigDecimal.valueOf(300));
        verify(allocationRepository).flush();
    }
}
