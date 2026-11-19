package vn.ipoms.entity.enums;

/**
 * Values of job_lens.lens_status; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum LensStatus {
    IN_PRODUCTION,
    WAITING_QC1,
    PASS_1,
    FAIL_1,
    WAITING_QC2,
    PASS_2,
    FAIL_2,
    WAITING_DISPOSITION,
    REWORK,
    REMADE,
    CANCELLED,
    READY_TO_DELIVERY,
    DELIVERED
}
