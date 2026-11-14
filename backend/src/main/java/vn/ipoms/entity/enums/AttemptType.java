package vn.ipoms.entity.enums;

/**
 * Values of production_job.attempt_type; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum AttemptType {
    ORIGINAL,
    REMAKE,
    WARRANTY_REMAKE
}
