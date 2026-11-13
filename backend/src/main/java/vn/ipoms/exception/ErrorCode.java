package vn.ipoms.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    BAD_REQUEST(HttpStatus.BAD_REQUEST, "Invalid request"),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Request validation failed"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication is required"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "Token is invalid or expired"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid username or password."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You do not have permission to perform this action"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "Resource already exists"),
    BUSINESS_RULE_VIOLATION(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated"),
    DEALER_TAX_CODE_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY,
            "The dealer has no tax code. Please update the tax code before creating the order."),
    INVALID_RX_DATA(HttpStatus.UNPROCESSABLE_ENTITY, "The order data is not valid"),
    DISCOUNT_APPROVAL_REASON_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY,
            "A reason is required for a discount above 65%"),
    CREDIT_APPROVAL_CONFIRMATION_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY,
            "The order is over the credit limit and will wait for approval"),
    FILE_STORAGE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "File storage error"),
    EXCEL_PROCESSING_ERROR(HttpStatus.BAD_REQUEST, "Excel file could not be processed"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");

    private final HttpStatus status;
    private final String defaultMessage;
}
