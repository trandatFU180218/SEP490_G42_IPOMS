package vn.ipoms.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Application error codes. {@code code} is the key of the message in messages.properties
 * (SRS message code where one exists).
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    BAD_REQUEST(HttpStatus.BAD_REQUEST, "ERR-BAD-REQUEST"),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "ERR-VALIDATION-FAILED"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "ERR-UNAUTHORIZED"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "MSG-CM-12"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "MSG-CM-09"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "MSG-CM-23"),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "MSG-CM-24"),
    // args: {0} field, {1} value
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "MSG-CM-16"),
    DEALER_TAX_CODE_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-05"),
    // args: {0} max discount percent
    DISCOUNT_APPROVAL_REASON_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-22"),
    CREDIT_APPROVAL_CONFIRMATION_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-34"),
    // args: {0} current status name
    ORDER_STATUS_CHANGE_NOT_ALLOWED(HttpStatus.CONFLICT, "MSG-CM-28"),
    ORDER_QUANTITY_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-38"),
    // args: {0} line number. TODO(CHECK): no SRS message code yet.
    MIRROR_COLOR_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "ERR-MIRROR-COLOR-REQUIRED"),
    // args: {0} eye, {1} |SPH| + |CYL|, {2} limit, {3} lens type, {4} index, {5} service name
    OVER_LIMIT_CONFIRMATION_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-06"),
    FILE_STORAGE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "ERR-FILE-STORAGE"),
    EXCEL_PROCESSING_ERROR(HttpStatus.BAD_REQUEST, "ERR-EXCEL-PROCESSING"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "ERR-INTERNAL");

    private final HttpStatus status;
    private final String code;
}
