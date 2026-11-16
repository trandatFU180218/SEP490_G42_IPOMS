package vn.ipoms.entity.enums;

/**
 * Values of dealer.status; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum DealerStatus {
    PENDING_APPROVAL,
    ACTIVE,
    REJECTED,
    INACTIVE
}
