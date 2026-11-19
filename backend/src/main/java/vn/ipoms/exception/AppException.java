package vn.ipoms.exception;

import lombok.Getter;

import java.util.List;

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

    public AppException(ErrorCode errorCode, Object... args) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = null;
    }

    public AppException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode.getCode(), cause);
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = null;
    }

    private AppException(ErrorCode errorCode, List<ErrorResponse.FieldViolation> fieldErrors, Object... args) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
        this.args = args;
        this.fieldErrors = fieldErrors;
    }

    public static AppException withFieldErrors(ErrorCode errorCode,
                                               List<ErrorResponse.FieldViolation> fieldErrors,
                                               Object... args) {
        return new AppException(errorCode, fieldErrors, args);
    }
}
