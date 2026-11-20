package vn.ipoms.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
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

        Object result = aspect.audit(joinPoint, annotation());

        assertThat(result).isEqualTo("done");
        assertThat(observedReason).hasValue("approved catalog correction");
        assertThat(AuditContext.currentReason()).isNull();
    }

    @Test
    void rejectsBlankReasonBeforeMutation() {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getArgs()).thenReturn(new Object[]{new ReasonRequest(" ")});

        assertThatThrownBy(() -> aspect.audit(joinPoint, annotation()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("audit reason is required");
    }

    private Auditable annotation() throws NoSuchMethodException {
        return Fixture.class.getDeclaredMethod("mutate", ReasonRequest.class)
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
        }
    }
}
