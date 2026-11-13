package vn.ipoms.entity.enums;

/**
 * Values of production_job.status; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum ProductionJobStatus {
    ACTIVE,
    COMPLETED,
    STOPPED
}
