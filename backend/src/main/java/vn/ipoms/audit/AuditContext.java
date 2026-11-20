package vn.ipoms.audit;

import org.springframework.util.StringUtils;

/** Request-thread metadata consumed by the Envers revision listener. */
public final class AuditContext {

    private static final ThreadLocal<String> REASON = new ThreadLocal<>();

    private AuditContext() {
    }

    public static Scope withReason(String reason) {
        String previous = REASON.get();
        REASON.set(StringUtils.hasText(reason) ? reason.trim() : null);
        return new Scope(previous);
    }

    static String currentReason() {
        return REASON.get();
    }

    public static final class Scope implements AutoCloseable {
        private final String previous;
        private boolean closed;

        private Scope(String previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            if (previous == null) {
                REASON.remove();
            } else {
                REASON.set(previous);
            }
        }
    }
}
