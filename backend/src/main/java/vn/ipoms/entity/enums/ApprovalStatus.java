package vn.ipoms.entity.enums;

/**
 * Values of status of credit_request and approval_request; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum ApprovalStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CLOSED
}
