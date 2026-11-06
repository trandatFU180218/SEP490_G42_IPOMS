package vn.ipoms.service.finance;

import java.math.BigDecimal;

public interface DealerCreditService {

    /**
     * Locks the dealer's credit row and checks its debt plus this amount against the limit.
     * Must run in the caller's transaction, so the lock holds until the order is saved (DR-24).
     * Throws RESOURCE_NOT_FOUND when the dealer has no credit row.
     */
    CreditCheckResult checkCredit(Long dealerId, BigDecimal orderAmount);

    /** Adds the order to the dealer's debt and writes the credit transaction. */
    void deductForOrder(Long dealerId, BigDecimal orderAmount, Long orderId, Long userId);
}
