package vn.ipoms.service.finance.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.CreditCalculationService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CreditCalculationServiceImpl implements CreditCalculationService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final DealerRepository dealerRepository;
    private final RxOrderRepository rxOrderRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final SystemParameterRepository systemParameterRepository;

    @Override
    public CreditStatusResponse calculate(Long dealerId, boolean includeBreakdown) {
        Dealer dealer = dealerRepository.findById(dealerId).orElseThrow(ResourceNotFoundException::new);
        int defaultTerm = intParameter("DEFAULT_PAYMENT_TERM_DAYS", 30);
        BigDecimal warningPercent = decimalParameter("CREDIT_WARNING_PERCENT", BigDecimal.valueOf(80));
        LocalDate today = LocalDate.now();

        List<CreditStatusResponse.DeliveredOrder> deliveredRows = new ArrayList<>();
        BigDecimal deliveredRemaining = ZERO;
        BigDecimal overdueAmount = ZERO;
        long overdueCount = 0;
        for (RxOrder order : rxOrderRepository
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscIdAsc(dealerId)) {
            BigDecimal allocated = paymentAllocationRepository.sumByOrderId(order.getId());
            BigDecimal remaining = order.getTotalAmount().subtract(allocated).max(ZERO);
            if (remaining.signum() == 0) {
                continue;
            }
            int term = order.getPaymentTermDays() == null ? defaultTerm : order.getPaymentTermDays();
            LocalDate deliveredDate = order.getDeliveredDate().toLocalDate();
            LocalDate dueDate = deliveredDate.plusDays(term);
            long overdueDays = dueDate.isBefore(today) ? ChronoUnit.DAYS.between(dueDate, today) : 0;
            if (overdueDays > 0) {
                overdueCount++;
                overdueAmount = overdueAmount.add(remaining);
            }
            deliveredRemaining = deliveredRemaining.add(remaining);
            deliveredRows.add(new CreditStatusResponse.DeliveredOrder(
                    order.getId(), order.getOrderCode(),
                    order.getBranch() == null ? null : order.getBranch().getName(),
                    deliveredDate, dueDate, order.getTotalAmount(), allocated,
                    remaining, overdueDays));
        }

        List<CreditStatusResponse.Payment> payments = new ArrayList<>();
        BigDecimal prepayment = ZERO;
        for (PaymentRequest payment : paymentRequestRepository
                .findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(dealerId, PaymentRequestStatus.CONFIRMED)) {
            BigDecimal allocated = paymentAllocationRepository.sumByPaymentRequestId(payment.getId());
            BigDecimal unallocated = payment.getActualAmount().subtract(allocated).max(ZERO);
            prepayment = prepayment.add(unallocated);
            payments.add(new CreditStatusResponse.Payment(payment.getId(), payment.getRequestCode(),
                    payment.getReceivedDate(), payment.getActualAmount(), allocated, unallocated,
                    payment.getStatus()));
        }

        List<CreditStatusResponse.OpenOrder> openRows = new ArrayList<>();
        BigDecimal openOrders = ZERO;
        EnumSet<OrderStatusCode> excluded = EnumSet.of(OrderStatusCode.DRAFT, OrderStatusCode.RETURNED,
                OrderStatusCode.CANCELLED);
        for (RxOrder order : rxOrderRepository
                .findByDealerIdAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(dealerId)) {
            OrderStatusCode code;
            try {
                code = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (order.isHoldCredit() || excluded.contains(code)) {
                continue;
            }
            openOrders = openOrders.add(order.getTotalAmount());
            openRows.add(new CreditStatusResponse.OpenOrder(order.getId(), order.getOrderCode(),
                    order.getBranch() == null ? null : order.getBranch().getName(),
                    order.getOrderStatus().getCode(), order.getTotalAmount()));
        }

        BigDecimal currentDebt = deliveredRemaining.subtract(prepayment);
        BigDecimal creditUsed = currentDebt.add(openOrders);
        BigDecimal available = dealer.getCreditLimit().subtract(creditUsed);
        BigDecimal pending = paymentRequestRepository.sumRequestedAmount(dealerId,
                List.of(PaymentRequestStatus.WAITING_EVIDENCE, PaymentRequestStatus.EVIDENCE_SUBMITTED));
        CreditStatusResponse.CreditStatus status = status(dealer.getCreditLimit(), creditUsed,
                overdueAmount, warningPercent);

        deliveredRows.sort(Comparator.comparing(CreditStatusResponse.DeliveredOrder::dueDate)
                .thenComparing(CreditStatusResponse.DeliveredOrder::deliveredDate)
                .thenComparing(CreditStatusResponse.DeliveredOrder::orderId));
        CreditStatusResponse.Breakdown breakdown = includeBreakdown
                ? new CreditStatusResponse.Breakdown(deliveredRows, openRows, payments) : null;
        return CreditStatusResponse.builder()
                .dealerId(dealerId).creditLimit(dealer.getCreditLimit())
                .paymentTermDays(dealer.getPaymentTermDays())
                .currentDebt(currentDebt).openOrders(openOrders).creditUsed(creditUsed)
                .availableCredit(available).prepayment(prepayment).pendingPayments(pending)
                .overdueCount(overdueCount).overdueAmount(overdueAmount).status(status)
                .breakdown(breakdown).build();
    }

    private CreditStatusResponse.CreditStatus status(BigDecimal limit, BigDecimal used,
                                                      BigDecimal overdue, BigDecimal warningPercent) {
        if (overdue.signum() > 0) return CreditStatusResponse.CreditStatus.OVERDUE;
        if (used.compareTo(limit) >= 0) return CreditStatusResponse.CreditStatus.OVER_LIMIT;
        BigDecimal threshold = limit.multiply(warningPercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        if (used.compareTo(threshold) >= 0) return CreditStatusResponse.CreditStatus.NEAR_LIMIT;
        return CreditStatusResponse.CreditStatus.NORMAL;
    }

    private int intParameter(String key, int fallback) {
        return systemParameterRepository.findByParamKey(key)
                .map(p -> {
                    try { return Integer.parseInt(p.getParamValue()); }
                    catch (NumberFormatException ex) { return fallback; }
                }).orElse(fallback);
    }

    private BigDecimal decimalParameter(String key, BigDecimal fallback) {
        return systemParameterRepository.findByParamKey(key)
                .map(p -> {
                    try { return new BigDecimal(p.getParamValue()); }
                    catch (NumberFormatException ex) { return fallback; }
                }).orElse(fallback);
    }
}
