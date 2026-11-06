package vn.ipoms.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Fixed rows of the priority_order lookup. Code refers to these constants, never to raw ids
 * or to priority_name. Missing rows are inserted at startup by the lookup seeder; existing
 * rows are left untouched, so a renamed priority_name is kept.
 */
@Getter
@RequiredArgsConstructor
public enum PriorityOrderCode {

    NORMAL(1L, "Normal"),
    URGENT(2L, "Urgent");

    private final Long id;
    private final String displayName;
}
