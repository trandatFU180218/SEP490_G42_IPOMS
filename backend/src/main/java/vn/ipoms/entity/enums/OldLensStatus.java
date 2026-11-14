package vn.ipoms.entity.enums;

/**
 * Values of warranty_request.old_lens_status; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum OldLensStatus {
    NOT_SENT,
    WILL_BE_SENT,
    WAITING_RETURN,
    SENT_BACK,
    RECEIVED_AT_LAB
}
