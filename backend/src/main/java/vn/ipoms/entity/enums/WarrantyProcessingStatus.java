package vn.ipoms.entity.enums;

/**
 * Values of warranty_request.processing_status (Table 2.12); set only when ACCEPTED; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 */
public enum WarrantyProcessingStatus {
    AWAITING_QC,
    APPROVED_FREE,
    CHARGEABLE,
    REJECTED,
    IN_PRODUCTION,
    CLOSED
}
