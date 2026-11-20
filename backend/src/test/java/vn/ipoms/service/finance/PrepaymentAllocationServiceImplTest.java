package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.impl.PrepaymentAllocationServiceImpl;

@ExtendWith(MockitoExtension.class)
class PrepaymentAllocationServiceImplTest {
    @Mock private RxOrderRepository orderRepository;
    @Mock private PaymentRequestRepository paymentRepository;
    @Mock private PaymentAllocationRepository allocationRepository;
    @Mock private SystemParameterRepository parameterRepository;
    @InjectMocks private PrepaymentAllocationServiceImpl service;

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
