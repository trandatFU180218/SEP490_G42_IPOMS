package vn.ipoms.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service-layer mutation whose actor, time, changed entities and reason must be audited.
 * {@code reasonArgument} points to either a String argument or a request DTO with a reason property.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    AuditAction action();

    String entity();

    int reasonArgument();
}
