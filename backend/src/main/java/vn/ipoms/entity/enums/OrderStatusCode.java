package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the order_status lookup (SRS Figure 2.7). Code refers to these constants,
 * never to raw ids or to name_status. Missing rows are inserted at startup by the lookup
 * seeder; existing rows are left untouched, so a renamed name_status is kept.
 */
@Getter
@RequiredArgsConstructor
public enum OrderStatusCode {

    DRAFT(1L, "Draft"),
    WAITING(2L, "Waiting"),
    PENDING(3L, "Pending"),
    RETURN(4L, "Return"),
    RECEIVED(5L, "Received"),
    WAITING_BLANK(6L, "Waiting blank"),
    WAITING_FOR_PROCESS(7L, "Waiting for process"),
    IN_PROCESS(8L, "In process"),
    READY_TO_DELIVERY(9L, "Ready to delivery"),
    ON_DELIVERING(10L, "On delivering"),
    SUCCESS_DELIVERY(11L, "Success delivery"),
    FAIL_DELIVERY(12L, "Fail delivery"),
    REJECT(13L, "Reject");

    private final Long id;
    private final String displayName;
}
