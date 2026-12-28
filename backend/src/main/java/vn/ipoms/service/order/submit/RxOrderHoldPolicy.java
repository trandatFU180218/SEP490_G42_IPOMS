package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.util.StringUtils;

/**
 * Holds of a submitted RX order: discount above the permitted maximum (Director, GBR-CM-19) and
 * credit used reaching the limit (Accountant or Director, GBR-CM-17). The two holds are independent.
 */
@Component
@RequiredArgsConstructor
public class RxOrderHoldPolicy {

    private static final String CREDIT_WARNING_PERCENT = "CREDIT_WARNING_PERCENT";
    private static final String MAX_DISCOUNT_PERCENT = "MAX_DISCOUNT_PERCENT";
    private static final String WARNING_CREDIT_NEAR_LIMIT = "MSG-CM-33";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final CreditCalculationService creditCalculationService;
    private final SystemParameterRepository systemParameterRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final CreditRequestRepository creditRequestRepository;
    private final UserRepository userRepository;
    private final CodeGeneratorService codeGeneratorService;

    /** Snapshot figures used by GBR-CM-17; creditUsed includes the order being submitted. */
    public record CreditFigures(BigDecimal currentDebt, BigDecimal openOrders,
                                BigDecimal creditUsed, long overdueCount,
                                BigDecimal overdueAmount) {
    }

    /**
     * GBR-CM-19: a discount above the permitted value waits for the Director. Returns the permitted value,
     * stored on the approval request. Without a reason: 422 MSG-CM-22, details: requestedPct, permittedPct.
     */
    public BigDecimal checkDiscount(RxOrder order, SubmitRxOrderRequest request) {
        BigDecimal permitted = permittedDiscount(order);
        if (order.getDiscountPct().compareTo(permitted) > 0) {
            String reason = StringUtils.trimToNull(request.getDiscountApprovalReason());
            if (reason == null) {
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("requestedPct", order.getDiscountPct());
                details.put("permittedPct", permitted);
                throw AppException.withDetails(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED, details, permitted);
            }
            order.setHoldDiscount(true);
            order.setHoldReason(reason);
        }
        return permitted;
    }

    /**
     * GBR-CM-17, GBR-AC-03: credit used = current debt + open orders, calculated (never stored,
     * DR-22). When credit used including this order reaches the limit, the order is held for the
     * Accountant or the Director; a held order is not counted in open orders until released.
     * Returns the figures before this order for the credit request snapshot. Without the caller's confirmation:
     * 422 MSG-CM-34, details: creditLimit, currentDebt, openOrders, prepayment, orderTotal, creditUsedAfter. A Dealer
     * or Branch account gets no details: a Branch sees no debt or credit (GBR-DE-04) and the order total after discount
     * is not shown on dealer screens (GBR-CM-08).
     */
    public CreditFigures checkCredit(RxOrder order, SubmitRxOrderRequest request, List<String> warningCodes) {
        Dealer dealer = order.getDealer();
        var credit = creditCalculationService.calculate(dealer.getId(), false);
        BigDecimal currentDebt = credit.currentDebt();
        BigDecimal openOrders = credit.openOrders();
        BigDecimal usedAfter = currentDebt.add(openOrders).add(order.getTotalAmount())
                .subtract(credit.prepayment()).max(BigDecimal.ZERO);
        if (usedAfter.compareTo(dealer.getCreditLimit()) >= 0) {
            if (!request.isCreditApprovalConfirmed()) {
                if (SecurityUtils.getCurrentDealerScope().isPresent()) {
                    throw new AppException(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
                }
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("creditLimit", dealer.getCreditLimit());
                details.put("currentDebt", currentDebt);
                details.put("openOrders", openOrders);
                details.put("prepayment", credit.prepayment());
                details.put("orderTotal", order.getTotalAmount());
                details.put("creditUsedAfter", usedAfter);
                throw AppException.withDetails(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED, details);
            }
            order.setHoldCredit(true);
        } else if (usedAfter.multiply(HUNDRED)
                .compareTo(dealer.getCreditLimit().multiply(decimalParameter(CREDIT_WARNING_PERCENT))) >= 0) {
            warningCodes.add(WARNING_CREDIT_NEAR_LIMIT);
        }
        return new CreditFigures(currentDebt, openOrders, usedAfter,
                credit.overdueCount(), credit.overdueAmount());
    }

    /** Discount approval request for the Director; returns its code. */
    public String createDiscountRequest(RxOrder order, BigDecimal permittedDiscount, Long userId) {
        ApprovalRequest saved = approvalRequestRepository.save(ApprovalRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.AP))
                .requestType(ApprovalRequestType.ORDER_DISCOUNT)
                .rxOrder(order)
                .requestedValue(order.getDiscountPct())
                .permittedValue(permittedDiscount)
                .reason(order.getHoldReason())
                .requestedBy(userRepository.getReferenceById(userId))
                .build());
        return saved.getRequestCode();
    }

    /** Created by the system (requested_by NULL) with the credit figures before this order (DR-21). */
    public String createCreditRequest(RxOrder order, CreditFigures figures) {
        CreditRequest saved = creditRequestRepository.save(CreditRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.CR))
                .dealer(order.getDealer())
                .rxOrder(order)
                .requestType(CreditRequestType.RELEASE_HELD_ORDER)
                .snapCreditLimit(order.getDealer().getCreditLimit())
                .snapCurrentDebt(figures.currentDebt())
                .snapOpenOrders(figures.openOrders())
                .snapCreditUsed(figures.creditUsed())
                .snapOverdueCount(figures.overdueCount())
                .snapOverdueAmount(figures.overdueAmount())
                .build());
        return saved.getRequestCode();
    }

    /**
     * A discount typed by Sales, or by CS on a "-BH" warranty order (UC-CS-14), is permitted up to
     * MAX_DISCOUNT_PERCENT. A "-BH" order copies the source of its original order, so it is recognised by
     * its warranty request first.
     * An order the dealer or branch placed is permitted up to the higher of the maximum and the dealer's
     * default discount, which the Director already approved: the dealer submits it at that default and is
     * never held, and Sales may change it when sending it again (UC-DE-13 steps 2.1, 6.1). The dealer side
     * cannot send again a discount above the default (RxOrderServiceImpl#resubmitReturnedOrder).
     */
    private BigDecimal permittedDiscount(RxOrder order) {
        BigDecimal maximum = decimalParameter(MAX_DISCOUNT_PERCENT);
        boolean salesOrWarrantyOrder = order.getWarrantyRequest() != null
                || order.getOrderSource() == OrderSource.SALES;
        if (salesOrWarrantyOrder) {
            return maximum;
        }

        return maximum.max(order.getDealer().getDefaultDiscountPct());
    }

    private BigDecimal decimalParameter(String key) {
        return systemParameterRepository.findByParamKey(key)
                .map(parameter -> new BigDecimal(parameter.getParamValue().trim()))
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));
    }
}
