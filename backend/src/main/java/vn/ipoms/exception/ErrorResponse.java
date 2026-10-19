package vn.ipoms.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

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

    public record FieldViolation(String field, String message) {
    }
}
