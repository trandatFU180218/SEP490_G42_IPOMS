package vn.ipoms.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service method whose successful execution is recorded in audit_log.
 *
 * <pre>
 * &#64;Auditable(action = AuditAction.UPDATE, entity = "RxOrder")
 * public RxOrderResponse update(Long id, UpdateRxOrderRequest request) {
 *     RxOrder order = ...;
 *     AuditContext.setEntityId(id);
 *     AuditContext.setOldValue(rxOrderMapper.toResponse(order)); // snapshot before change
 *     AuditContext.setReason(request.getReason());
 *     ...
 *     return response;                                         // recorded as new value
 * }
 * </pre>
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    AuditAction action();

    /** Logical entity name, e.g. "RxOrder". */
    String entity();

    /** Whether the method's return value is stored as new_value. */
    boolean recordResult() default true;
}
