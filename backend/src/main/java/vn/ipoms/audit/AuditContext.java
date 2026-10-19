package vn.ipoms.audit;

/**
 * Per-request holder that lets an {@link Auditable} method pass the entity id,
 * the old value and the reason to AuditAspect. Cleared by the aspect after each call.
 */
public final class AuditContext {

    private static final ThreadLocal<Data> HOLDER = ThreadLocal.withInitial(Data::new);

    private AuditContext() {
    }

    public static void setEntityId(Object entityId) {
        HOLDER.get().entityId = entityId == null ? null : entityId.toString();
    }

    public static void setOldValue(Object oldValue) {
        HOLDER.get().oldValue = oldValue;
    }

    public static void setReason(String reason) {
        HOLDER.get().reason = reason;
    }

    static Data get() {
        return HOLDER.get();
    }

    static void clear() {
        HOLDER.remove();
    }

    static final class Data {
        String entityId;
        Object oldValue;
        String reason;
    }
}
