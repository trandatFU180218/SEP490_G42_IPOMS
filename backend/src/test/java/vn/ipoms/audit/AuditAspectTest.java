package vn.ipoms.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditAspectTest {

    private final AuditAspect aspect = new AuditAspect();

    @Test
    void exposesDtoReasonOnlyWhileMutationProceeds() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        AtomicReference<String> observedReason = new AtomicReference<>();
        ReasonRequest request = new ReasonRequest("  approved catalog correction  ");
        when(joinPoint.getArgs()).thenReturn(new Object[]{request});
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            observedReason.set(AuditContext.currentReason());
            return "done";
        });

        Object result = aspect.audit(joinPoint, annotation("mutate"));

        assertThat(result).isEqualTo("done");
        assertThat(observedReason).hasValue("approved catalog correction");
        assertThat(AuditContext.currentReason()).isNull();
    }

    @Test
    void rejectsBlankReasonBeforeMutationAsValidationError() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getArgs()).thenReturn(new Object[]{new ReasonRequest(" ")});
        Auditable required = annotation("mutate");

        assertThatThrownBy(() -> aspect.audit(joinPoint, required))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(joinPoint, never()).proceed();
    }

    @Test
    void optionalReasonProceedsWithNullReasonWhenBlank() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        AtomicReference<String> observedReason = new AtomicReference<>("unset");
        when(joinPoint.getArgs()).thenReturn(new Object[]{new ReasonRequest("  ")});
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            observedReason.set(AuditContext.currentReason());
            return "done";
        });

        assertThat(aspect.audit(joinPoint, annotation("maintain"))).isEqualTo("done");
        assertThat(observedReason.get()).isNull();
    }

    @Test
    void optionalReasonIsKeptTrimmedWhenSent() throws Throwable {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        AtomicReference<String> observedReason = new AtomicReference<>();
        when(joinPoint.getArgs()).thenReturn(new Object[]{new ReasonRequest("  fix typo ")});
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            observedReason.set(AuditContext.currentReason());
            return null;
        });

        aspect.audit(joinPoint, annotation("maintain"));

        assertThat(observedReason).hasValue("fix typo");
    }

    private Auditable annotation(String method) throws NoSuchMethodException {
        return Fixture.class.getDeclaredMethod(method, ReasonRequest.class)
                .getAnnotation(Auditable.class);
    }

    static final class ReasonRequest {
        private final String reason;

        ReasonRequest(String reason) {
            this.reason = reason;
        }

        public String getReason() {
            return reason;
        }
    }

    private static final class Fixture {
        @Auditable(action = AuditAction.UPDATE, entity = "Fixture", reasonArgument = 0)
        void mutate(ReasonRequest request) {
            // annotation carrier only
        }

        @Auditable(action = AuditAction.UPDATE, entity = "Fixture", reasonArgument = 0, reasonRequired = false)
        void maintain(ReasonRequest request) {
            // annotation carrier only
        }
    }
}
