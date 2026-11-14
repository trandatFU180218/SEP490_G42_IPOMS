package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the role table (section 4.1), seeded by Migrate_V11.sql. The constant name equals
 * role.code, which is also the Spring authority without the ROLE_ prefix.
 */
@Getter
@RequiredArgsConstructor
public enum RoleCode {

    DEALER(1L),
    BRANCH(2L),
    SALES(3L),
    CS(4L),
    LAB_LEADER(5L),
    QC(6L),
    WORKER(7L),
    ACCOUNTANT(8L),
    DIRECTOR(9L),
    ADMIN(10L);

    private final Long id;
}
