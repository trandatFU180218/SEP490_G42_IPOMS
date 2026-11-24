package vn.ipoms.audit;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

/** Opens the reason scope around service mutations; Envers records old/new entity values. */
@Aspect
@Component
@Slf4j
public class AuditAspect {

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        String reason = resolveReason(joinPoint.getArgs(), auditable.reasonArgument());
        reason = StringUtils.hasText(reason) ? reason.trim() : null;
        if (reason == null && auditable.reasonRequired()) {
            throw new AppException(ErrorCode.VALIDATION_FAILED);
        }
        log.debug("Auditing {} on {}", auditable.action(), auditable.entity());
        try (AuditContext.Scope ignored = AuditContext.withReason(reason)) {
            return joinPoint.proceed();
        }
    }

    private String resolveReason(Object[] arguments, int index) {
        if (index < 0 || index >= arguments.length || arguments[index] == null) {
            return null;
        }
        Object argument = arguments[index];
        if (argument instanceof String value) {
            return value;
        }
        PropertyDescriptor descriptor = BeanUtils.getPropertyDescriptor(argument.getClass(), "reason");
        if (descriptor == null || descriptor.getReadMethod() == null) {
            return null;
        }
        try {
            Method getter = descriptor.getReadMethod();
            return (String) getter.invoke(argument);
        } catch (ReflectiveOperationException | ClassCastException exception) {
            throw new IllegalArgumentException("Cannot read audit reason from "
                    + argument.getClass().getSimpleName(), exception);
        }
    }
}
