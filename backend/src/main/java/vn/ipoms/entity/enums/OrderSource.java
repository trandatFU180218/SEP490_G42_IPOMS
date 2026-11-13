package vn.ipoms.entity.enums;

/**
 * Values of rx_order.order_source: who placed the order; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum OrderSource {
    DEALER,
    BRANCH,
    SALES
}
