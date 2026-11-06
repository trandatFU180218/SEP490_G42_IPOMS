package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the request_type lookup. An order in status WAITING has a pending request of
 * one of these types, which tells who must approve it. Missing rows are inserted at startup
 * by the lookup seeder; existing rows are left untouched, so a renamed name_type is kept.
 */
@Getter
@RequiredArgsConstructor
public enum RequestTypeCode {

    /** Discount above 65%, approved by BOD / Manager (GBR-19). */
    DISCOUNT_APPROVAL(1L, "Discount approval"),

    /** Over the credit limit or overdue debt, approved by the Accountant (GBR-17). */
    CREDIT_APPROVAL(2L, "Credit approval");

    private final Long id;
    private final String displayName;
}
