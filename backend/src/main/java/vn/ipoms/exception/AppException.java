package vn.ipoms.exception;

import lombok.Getter;

import java.util.List;
import java.util.Map;

/**
 * Base class for all application exceptions. The client message is resolved by
 * GlobalExceptionHandler from messages.properties using {@code errorCode.code} and {@code args}
 * (args fill {0}, {1}... in that order).
 */
@Getter
public class AppException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object[] args;
    private final transient List<ErrorResponse.FieldViolation> fieldErrors;
    /** Structured values sent in ErrorResponse.details; null for most errors. */
    private final transient Map<String, Object> details;

    public AppException(ErrorCode errorCode, Object... args) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = null;
        this.details = null;
    }

    public AppException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode.getCode(), cause);
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = null;
        this.details = null;
    }

    private AppException(ErrorCode errorCode, List<ErrorResponse.FieldViolation> fieldErrors,
                         Map<String, Object> details, Object... args) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = fieldErrors;
        this.details = details;
    }

    public static AppException withFieldErrors(ErrorCode errorCode,
                                               List<ErrorResponse.FieldViolation> fieldErrors,
                                               Object... args) {
        return new AppException(errorCode, fieldErrors, null, args);
    }

    /** An error that also sends structured values to the screen (ErrorResponse.details); args still fill the message. */
    public static AppException withDetails(ErrorCode errorCode, Map<String, Object> details, Object... args) {
        return new AppException(errorCode, null, details, args);
    }
}
