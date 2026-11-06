package vn.ipoms.service.finance;

/** Result of checking a dealer's debt, including the new order, against its credit limit (GBR-17). */
public enum CreditCheckResult {

    /** Below 80% of the limit. */
    WITHIN_LIMIT,

    /** 80-99% of the limit: the order proceeds with warning MSG33. */
    NEAR_LIMIT,

    /** At or above the limit: the order waits for a CREDIT_APPROVAL request. */
    OVER_LIMIT
}
