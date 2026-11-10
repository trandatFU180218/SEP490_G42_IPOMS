package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the request_status lookup. The server sets these from action endpoints.
 * Missing rows are inserted at startup by the lookup seeder; existing rows are left
 * untouched, so a renamed name_status is kept.
 */
@Getter
@RequiredArgsConstructor
public enum RequestStatusCode {

    PENDING(1L, "Pending"),
    APPROVED(2L, "Approved"),
    REJECTED(3L, "Rejected");

    private final Long id;
    private final String displayName;
}
