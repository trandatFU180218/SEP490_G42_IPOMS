package vn.ipoms.audit;

/** Business mutations that must produce a durable audit revision. */
public enum AuditAction {
    CREATE,
    UPDATE,
    ACTIVATE,
    DEACTIVATE,
    DELETE,
    ASSIGN,
    RESET,
    IMPORT,
    VERIFY,
    APPROVE,
    REJECT,
    CONFIRM,
    PUBLISH,
    EXPORT
}
