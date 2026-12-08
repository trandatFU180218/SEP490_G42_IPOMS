package vn.ipoms.service.finance.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository.OrderAllocationTotal;
import vn.ipoms.repository.finance.PaymentAllocationRepository.PaymentAllocationTotal;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository.DealerRequestedAmount;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CreditCalculationServiceImpl implements CreditCalculationService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final List<PaymentRequestStatus> PENDING_PAYMENT_STATUSES =
            List.of(PaymentRequestStatus.WAITING_EVIDENCE, PaymentRequestStatus.EVIDENCE_SUBMITTED);
    /** Submitted orders that are not open orders (GBR-AC-03) and are never released. */
    private static final EnumSet<OrderStatusCode> NOT_OPEN_STATUSES = EnumSet.of(
            OrderStatusCode.DRAFT, OrderStatusCode.RETURNED, OrderStatusCode.CANCELLED);
    private static final List<Long> CREDIT_OPEN_ORDER_EXCLUDED_STATUS_IDS = List.of(
            OrderStatusCode.RETURNED.getId(), OrderStatusCode.CANCELLED.getId());
    static final String AUTO_RELEASE_NOTE = "Auto-released: back within the credit limit";

    private record CreditParameters(
            int defaultTerm, LocalDate today, LocalDate dueSoonEnd, BigDecimal warningPercent) {
    }

    private final DealerRepository dealerRepository;
    private final RxOrderRepository rxOrderRepository;
    private final PaymentRequestRepository paymentRequestRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final SystemParameterRepository systemParameterRepository;
    private final CreditRequestRepository creditRequestRepository;

    @Override
    public CreditStatusResponse calculate(Long dealerId, boolean includeBreakdown) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(ResourceNotFoundException::new);
        CreditParameters parameters = creditParameters();

        var deliveredOrders = rxOrderRepository
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(dealerId);
        var openOrders = rxOrderRepository
                .findOpenOrdersForCredit(dealerId, CREDIT_OPEN_ORDER_EXCLUDED_STATUS_IDS);
        var confirmedPayments = paymentRequestRepository
                .findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(
                        dealerId, PaymentRequestStatus.CONFIRMED);
        var paymentIds = confirmedPayments.stream().map(PaymentRequest::getId).toList();

        Map<Long, List<PaymentAllocation>> allocationsByPayment =
                includeBreakdown && !paymentIds.isEmpty()
                        ? paymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc(paymentIds)
                                .stream()
                                .collect(Collectors.groupingBy(row -> row.getPaymentRequest().getId()))
                        : Map.of();

        return summarize(
                dealer, parameters, deliveredOrders, openOrders, confirmedPayments,
                allocatedByOrder(deliveredOrders), allocatedByPayment(paymentIds),
                allocationsByPayment,
                paymentRequestRepository.sumRequestedAmount(dealerId, PENDING_PAYMENT_STATUSES),
                includeBreakdown);
    }

    @Override
    public Map<Long, CreditStatusResponse> calculateSummaries(Collection<Long> dealerIds) {
        if (dealerIds.isEmpty()) {
            return Map.of();
        }

        var dealers = dealerRepository.findAllById(dealerIds);
        var ids = dealers.stream().map(Dealer::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }

        CreditParameters parameters = creditParameters();
        var deliveredOrders = rxOrderRepository
                .findByDealerIdInAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(ids);
        var openOrders = rxOrderRepository
                .findOpenOrdersForCreditIn(ids, CREDIT_OPEN_ORDER_EXCLUDED_STATUS_IDS);
        var confirmedPayments = paymentRequestRepository
                .findByDealerIdInAndStatusOrderByReceivedDateAscIdAsc(ids, PaymentRequestStatus.CONFIRMED);

        var deliveredByDealer = deliveredOrders.stream()
                .collect(Collectors.groupingBy(order -> order.getDealer().getId()));
        var openByDealer = openOrders.stream()
                .collect(Collectors.groupingBy(order -> order.getDealer().getId()));
        var confirmedByDealer = confirmedPayments.stream()
                .collect(Collectors.groupingBy(payment -> payment.getDealer().getId()));

        var orderTotals = allocatedByOrder(deliveredOrders);
        var paymentTotals = allocatedByPayment(
                confirmedPayments.stream().map(PaymentRequest::getId).toList());
        var pendingByDealer = paymentRequestRepository
                .sumRequestedAmountByDealerIds(ids, PENDING_PAYMENT_STATUSES)
                .stream()
                .collect(Collectors.toMap(DealerRequestedAmount::getDealerId, DealerRequestedAmount::getAmount));

        return dealers.stream().collect(Collectors.toMap(Dealer::getId, dealer -> {
            Long id = dealer.getId();
            return summarize(
                    dealer, parameters,
                    deliveredByDealer.getOrDefault(id, List.of()),
                    openByDealer.getOrDefault(id, List.of()),
                    confirmedByDealer.getOrDefault(id, List.of()),
                    orderTotals, paymentTotals, Map.of(),
                    pendingByDealer.getOrDefault(id, ZERO), false);
        }));
    }

    @Override
    @Transactional
    public List<RxOrder> releaseHeldOrders(Long dealerId) {
        // Dealer row lock: two confirmations / limit changes of one dealer cannot release twice.
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(ResourceNotFoundException::new);
        List<RxOrder> held = rxOrderRepository
                .findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(
                        dealerId);
        if (held.isEmpty()) {
            return List.of();
        }
        // Credit used already excludes orders held for credit (open orders skip them, GBR-AC-03).
        BigDecimal base = calculate(dealerId, false).creditUsed();
        List<RxOrder> released = new ArrayList<>();
        for (RxOrder order : held) {
            if (!isOpenStatus(order)) {
                continue;
            }
            BigDecimal usedAfter = base.add(order.getTotalAmount());
            if (usedAfter.compareTo(dealer.getCreditLimit()) >= 0) {
                break; // oldest first: a later, smaller order never jumps the queue
            }
            order.setHoldCredit(false);
            rxOrderRepository.save(order);
            closeReleaseRequest(order);
            base = usedAfter;
            released.add(order);
        }
        return released;
    }

    private boolean isOpenStatus(RxOrder order) {
        try {
            return !NOT_OPEN_STATUSES.contains(OrderStatusCode.valueOf(order.getOrderStatus().getCode()));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /** The order no longer needs a decision: the system closes its pending release request. */
    private void closeReleaseRequest(RxOrder order) {
        creditRequestRepository.findFirstByRxOrderIdAndStatus(order.getId(), ApprovalStatus.PENDING)
                .filter(request -> request.getRequestType() == CreditRequestType.RELEASE_HELD_ORDER)
                .ifPresent(request -> {
                    request.setStatus(ApprovalStatus.CLOSED);
                    request.setDecidedBy(null);
                    request.setDecidedAt(DateTimeUtils.now());
                    request.setDecisionNote(AUTO_RELEASE_NOTE);
                    creditRequestRepository.save(request);
                });
    }

    private CreditParameters creditParameters() {
        LocalDate today = DateTimeUtils.today();
        return new CreditParameters(
                intParameter("DEFAULT_PAYMENT_TERM_DAYS", 30),
                today,
                today.plusDays(intParameter("DUE_SOON_PAYMENT_DAYS", 5)),
                decimalParameter("CREDIT_WARNING_PERCENT", BigDecimal.valueOf(80)));
    }

    private Map<Long, BigDecimal> allocatedByOrder(List<RxOrder> orders) {
        var ids = orders.stream().map(RxOrder::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return paymentAllocationRepository.sumConfirmedByOrderIds(ids).stream()
                .collect(Collectors.toMap(OrderAllocationTotal::getOrderId, OrderAllocationTotal::getAmount));
    }

    private Map<Long, BigDecimal> allocatedByPayment(List<Long> paymentIds) {
        if (paymentIds.isEmpty()) {
            return Map.of();
        }
        return paymentAllocationRepository.sumByPaymentRequestIds(paymentIds).stream()
                .collect(Collectors.toMap(
                        PaymentAllocationTotal::getPaymentRequestId, PaymentAllocationTotal::getAmount));
    }

    private CreditStatusResponse summarize(
            Dealer dealer,
            CreditParameters parameters,
            List<RxOrder> deliveredOrders,
            List<RxOrder> openOrders,
            List<PaymentRequest> confirmedPayments,
            Map<Long, BigDecimal> allocatedByOrder,
            Map<Long, BigDecimal> allocatedByPayment,
            Map<Long, List<PaymentAllocation>> allocationsByPayment,
            BigDecimal pendingPayments,
            boolean includeBreakdown) {
        Long dealerId = dealer.getId();
        int defaultTerm = parameters.defaultTerm();
        LocalDate today = parameters.today();
        LocalDate dueSoonEnd = parameters.dueSoonEnd();
        BigDecimal warningPercent = parameters.warningPercent();

        List<CreditStatusResponse.DeliveredOrder> deliveredRows = new ArrayList<>();
        BigDecimal deliveredRemaining = ZERO;
        BigDecimal overdueAmount = ZERO;
        long overdueCount = 0;
        BigDecimal dueSoonAmount = ZERO;
        long dueSoonCount = 0;
        for (RxOrder order : deliveredOrders) {
            BigDecimal allocated = allocatedByOrder.getOrDefault(order.getId(), ZERO);
            BigDecimal remaining = order.getTotalAmount().subtract(allocated).max(ZERO);
            if (remaining.signum() == 0) {
                continue;
            }
            int term = order.getPaymentTermDays() == null ? defaultTerm : order.getPaymentTermDays();
            LocalDate deliveredDate = order.getDeliveredDate().toLocalDate();
            LocalDate dueDate = deliveredDate.plusDays(term);
            long overdueDays = dueDate.isBefore(today) ? ChronoUnit.DAYS.between(dueDate, today) : 0;
            boolean dueSoon = overdueDays == 0 && !dueDate.isAfter(dueSoonEnd);
            if (overdueDays > 0) {
                overdueCount++;
                overdueAmount = overdueAmount.add(remaining);
            }
            if (dueSoon) {
                dueSoonCount++;
                dueSoonAmount = dueSoonAmount.add(remaining);
            }
            deliveredRemaining = deliveredRemaining.add(remaining);
            if (includeBreakdown) {
                deliveredRows.add(new CreditStatusResponse.DeliveredOrder(
                        order.getId(), order.getOrderCode(),
                        order.getBranch() == null ? null : order.getBranch().getName(),
                        deliveredDate, dueDate, order.getTotalAmount(), allocated,
                        remaining, overdueDays, dueSoon));
            }
        }

        List<CreditStatusResponse.Payment> payments = new ArrayList<>();
        BigDecimal prepayment = ZERO;
        for (PaymentRequest payment : confirmedPayments) {
            BigDecimal allocated = allocatedByPayment.getOrDefault(payment.getId(), ZERO);
            BigDecimal unallocated = payment.getActualAmount().subtract(allocated).max(ZERO);
            prepayment = prepayment.add(unallocated);
            if (includeBreakdown) {
                var allocations = allocationsByPayment.getOrDefault(payment.getId(), List.of())
                        .stream()
                        .map(row -> new CreditStatusResponse.Allocation(
                                row.getRxOrder().getId(),
                                row.getRxOrder().getOrderCode(),
                                row.getAmount(),
                                row.getAllocatedAt()))
                        .toList();
                payments.add(new CreditStatusResponse.Payment(payment.getId(), payment.getRequestCode(),
                        payment.getReceivedDate(), payment.getActualAmount(), allocated, unallocated,
                        payment.getStatus(), allocations));
            }
        }

        List<CreditStatusResponse.OpenOrder> openRows = new ArrayList<>();
        BigDecimal openOrderAmount = ZERO;
        EnumSet<OrderStatusCode> excluded = NOT_OPEN_STATUSES;
        for (RxOrder order : openOrders) {
            OrderStatusCode code;
            try {
                code = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
            } catch (IllegalArgumentException ex) {
                continue;
            }
            // A free warranty "-BH" order (0 VND) is not a debt (file 00 §5, update 03/12/2026).
            if (order.isHoldCredit() || excluded.contains(code) || order.getTotalAmount().signum() <= 0) {
                continue;
            }
            openOrderAmount = openOrderAmount.add(order.getTotalAmount());
            if (includeBreakdown) {
                openRows.add(new CreditStatusResponse.OpenOrder(order.getId(), order.getOrderCode(),
                        order.getBranch() == null ? null : order.getBranch().getName(),
                        order.getOrderStatus().getCode(), order.getTotalAmount()));
            }
        }

        BigDecimal creditUsed = deliveredRemaining.add(openOrderAmount).subtract(prepayment).max(ZERO);
        BigDecimal available = dealer.getCreditLimit().subtract(creditUsed);
        CreditStatusResponse.CreditStatus status = CreditStatusResponse.CreditStatus
                .fromAmounts(dealer.getCreditLimit(), creditUsed, warningPercent);
        CreditStatusResponse.Breakdown breakdown = includeBreakdown
                ? new CreditStatusResponse.Breakdown(deliveredRows, openRows, payments) : null;
        return CreditStatusResponse.builder()
                .dealerId(dealerId).creditLimit(dealer.getCreditLimit())
                .paymentTermDays(dealer.getPaymentTermDays())
                .currentDebt(deliveredRemaining).openOrders(openOrderAmount).creditUsed(creditUsed)
                .availableCredit(available).prepayment(prepayment).pendingPayments(pendingPayments)
                .overdueCount(overdueCount).overdueAmount(overdueAmount).status(status)
                .dueSoonCount(dueSoonCount).dueSoonAmount(dueSoonAmount)
                .breakdown(breakdown).build();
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
