package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyCollection;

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

import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository.OrderAllocationTotal;
import vn.ipoms.repository.finance.PaymentAllocationRepository.PaymentAllocationTotal;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.impl.CreditCalculationServiceImpl;

@ExtendWith(MockitoExtension.class)
class CreditCalculationServiceImplTest {
    @Mock private DealerRepository dealerRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private PaymentRequestRepository paymentRequestRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private SystemParameterRepository systemParameterRepository;

    @InjectMocks private CreditCalculationServiceImpl service;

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
