package vn.ipoms.entity.enums;

/**
 * Values of auth_event.event_type; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum AuthEventType {
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    ACCOUNT_LOCKED,
    PASSWORD_CHANGED,
    PASSWORD_RESET,
    PIN_RESET,
    EXPORT
}
