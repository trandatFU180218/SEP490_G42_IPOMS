package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the order_status lookup (Table 2.7), seeded by Migrate_V11.sql. Code refers to
 * these constants, never to raw ids or to the display name.
 */
@Getter
@RequiredArgsConstructor
public enum OrderStatusCode {

    DRAFT(1L),
    PENDING(2L),
    RETURNED(3L),
    RECEIVED(4L),
    WAITING_BLANK(5L),
    REJECTED(6L),
    READY_FOR_PRODUCTION(7L),
    IN_PROCESS(8L),
    READY_TO_DELIVERY(9L),
    ON_DELIVERING(10L),
    SUCCESS_DELIVERY(11L),
    FAIL_DELIVERY(12L),
    WARRANTY_IN_PROGRESS(13L),
    CANCELLED(14L);

    private final Long id;
}
