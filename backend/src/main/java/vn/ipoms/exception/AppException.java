package vn.ipoms.exception;

import lombok.Getter;

/**
 * Base class for all application exceptions. The client message is resolved by
 * GlobalExceptionHandler from messages.properties using {@code errorCode.code} and {@code args}
 * (args fill {0}, {1}... in that order).
 */
@Getter
public class AppException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Object[] args;

    public AppException(ErrorCode errorCode, Object... args) {
        super(errorCode.getCode());
        this.errorCode = errorCode;
        this.args = args;
    }

    public AppException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode.getCode(), cause);
        this.errorCode = errorCode;
        this.args = args;
    }
}
