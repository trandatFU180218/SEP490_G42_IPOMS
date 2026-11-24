package vn.ipoms.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service-layer mutation whose actor, time, changed entities and reason must be audited.
 * {@code reasonArgument} points to either a String argument or a request DTO with a reason property.
 * {@code reasonRequired = false} lets the caller omit the reason (Admin maintenance UCs where the SRS asks for none);
 * the revision is still written with actor, time and before/after values, its reason left null.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    AuditAction action();

    String entity();

    int reasonArgument();

    boolean reasonRequired() default true;
}
