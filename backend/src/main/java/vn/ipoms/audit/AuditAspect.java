package vn.ipoms.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.ipoms.entity.AuditLog;
import vn.ipoms.repository.AuditLogRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;

/**
 * Writes one audit_log row after every successful {@link Auditable} method.
 * Runs inside the caller's transaction, so the log is rolled back with the business change.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            AuditContext.Data context = AuditContext.get();
            AuditLog auditLog = AuditLog.builder()
                    .actor(SecurityUtils.getCurrentUsername().orElse(AppConstants.SYSTEM_USER))
                    .action(auditable.action())
                    .entityName(auditable.entity())
                    .entityId(context.entityId)
                    .oldValue(toJson(context.oldValue))
                    .newValue(auditable.recordResult() ? toJson(result) : null)
                    .reason(context.reason)
                    .ipAddress(currentIp())
                    .createdAt(DateTimeUtils.now())
                    .build();
            auditLogRepository.save(auditLog);
            return result;
        } finally {
            AuditContext.clear();
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            log.warn("Could not serialize audit value of type {}", value.getClass().getName(), e);
            return String.valueOf(value);
        }
    }

    private String currentIp() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null && !forwarded.isBlank()
                ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();
    }
}
