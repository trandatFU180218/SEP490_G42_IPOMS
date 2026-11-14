package vn.ipoms.entity.enums;

/**
 * Values of stage_execution.status (Table 2.9); stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum StageExecutionStatus {
    NOT_STARTED,
    IN_PROCESS,
    FINISHED,
    STOPPED
}
