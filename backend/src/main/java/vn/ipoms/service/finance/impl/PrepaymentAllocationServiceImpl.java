package vn.ipoms.service.finance.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.PrepaymentAllocationService;

/** Applies prepayment once, when an order first becomes debt at ON_DELIVERING. */
@Service
@RequiredArgsConstructor
public class PrepaymentAllocationServiceImpl implements PrepaymentAllocationService {
    private final RxOrderRepository orderRepository;
    private final PaymentRequestRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final SystemParameterRepository parameterRepository;

    @Override
    @Transactional
    public void onFirstDelivery(Long orderId, LocalDateTime deliveredAt) {
        var order = orderRepository.findByIdForFinanceUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);
        if (order.getDeliveredDate() != null) return;
        order.setDeliveredDate(deliveredAt);
        int term = order.getDealer().getPaymentTermDays() == null
                ? defaultPaymentTerm() : order.getDealer().getPaymentTermDays();
        order.setPaymentTermDays(term);
        orderRepository.save(order);

        BigDecimal remainingDebt = order.getTotalAmount();
        for (var payment : paymentRepository.findConfirmedForAllocation(order.getDealer().getId())) {
            if (remainingDebt.signum() <= 0) break;
            BigDecimal alreadyAllocated = allocationRepository.sumByPaymentRequestId(payment.getId());
            BigDecimal available = payment.getActualAmount().subtract(alreadyAllocated).max(BigDecimal.ZERO);
            if (available.signum() == 0) continue;
            BigDecimal allocated = available.min(remainingDebt);
            allocationRepository.save(PaymentAllocation.builder().paymentRequest(payment)
                    .rxOrder(order).amount(allocated).build());
            remainingDebt = remainingDebt.subtract(allocated);
        }
        allocationRepository.flush();
    }

    private int defaultPaymentTerm() {
        return parameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS").map(parameter -> {
            try { return Integer.parseInt(parameter.getParamValue()); }
            catch (NumberFormatException ignored) { return 30; }
        }).orElse(30);
    }
}
