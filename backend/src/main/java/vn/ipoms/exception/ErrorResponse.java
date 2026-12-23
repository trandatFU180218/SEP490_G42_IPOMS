package vn.ipoms.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter
@Builder
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class ErrorResponse {

    @Builder.Default
    private final boolean success = false;
    @Builder.Default
    private final Instant timestamp = Instant.now();
    private final int status;
    private final String code;
    private final String message;
    private final String path;
    private final List<FieldViolation> errors;
    /**
     * Structured values of the error for the screen, e.g. the figures of a confirmation the user must answer
     * (OVER_LIMIT_CONFIRMATION_REQUIRED, DISCOUNT_APPROVAL_REASON_REQUIRED, CREDIT_APPROVAL_CONFIRMATION_REQUIRED).
     * Left out when empty; message stays the readable text.
     */
    private final Map<String, Object> details;

    public record FieldViolation(String field, String message) {
    }
}
