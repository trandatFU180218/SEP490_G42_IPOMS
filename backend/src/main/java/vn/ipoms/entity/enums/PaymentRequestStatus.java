package vn.ipoms.entity.enums;

/**
 * Values of payment_request.status; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum PaymentRequestStatus {
    WAITING_EVIDENCE,
    EVIDENCE_SUBMITTED,
    CONFIRMED,
    REJECTED,
    CANCELLED
}
