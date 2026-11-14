package vn.ipoms.entity.enums;

/**
 * Values of warranty_request.request_status (Table 2.12); stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum WarrantyRequestStatus {
    SUBMITTED,
    CANCELLED,
    REJECTED_BY_CS,
    ACCEPTED
}
