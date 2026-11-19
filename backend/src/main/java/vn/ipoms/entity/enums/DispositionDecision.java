package vn.ipoms.entity.enums;

/**
 * Values of lab_disposition.decision (Table 2.11); stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum DispositionDecision {
    REWORK,
    REMAKE,
    CANCELLED
}
