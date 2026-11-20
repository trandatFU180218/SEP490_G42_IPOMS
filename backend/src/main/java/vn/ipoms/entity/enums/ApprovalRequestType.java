package vn.ipoms.entity.enums;

/**
 * Values of approval_request.request_type (DR-25); stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum ApprovalRequestType {
    NEW_DEALER_TERMS,
    DEALER_DISCOUNT,
    ORDER_DISCOUNT,
    WARRANTY_PRICE
}
