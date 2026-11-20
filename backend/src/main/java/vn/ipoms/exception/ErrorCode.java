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
    AMOUNT_ABOVE_DEBT(HttpStatus.CONFLICT, "MSG-SL-18"),
    BANK_ACCOUNT_NOT_SET(HttpStatus.CONFLICT, "MSG-SL-21"),
    PAYMENT_REQUEST_STATE_CHANGED(HttpStatus.CONFLICT, "MSG-SL-59"),
    PAYMENT_EVIDENCE_REQUIRED(HttpStatus.BAD_REQUEST, "MSG-CM-02"),
    INVALID_PAYMENT_EVIDENCE_FILES(HttpStatus.BAD_REQUEST, "MSG-SL-58"),
    ORDER_STATE_CHANGED(HttpStatus.CONFLICT, "ERR-ORDER-STATE-CHANGED"),
    ORDER_NOT_READY(HttpStatus.CONFLICT, "ERR-ORDER-NOT-READY"),
    SETUP_LOCKED(HttpStatus.CONFLICT, "ERR-SETUP-LOCKED"),
    SETUP_INCOMPLETE(HttpStatus.BAD_REQUEST, "ERR-SETUP-INCOMPLETE"),
    // args: {0} jobNo
    JOB_NUMBER_IN_USE(HttpStatus.CONFLICT, "MSG-LL-03"),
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
