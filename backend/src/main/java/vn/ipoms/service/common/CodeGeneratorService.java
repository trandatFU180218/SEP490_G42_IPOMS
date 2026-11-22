package vn.ipoms.service.common;

import vn.ipoms.entity.enums.CodeType;

/**
 * Business codes taken from the shared code_sequence counters (docs/code-rules.md). Must run
 * inside the transaction that saves the record, so a rollback also gives the seq back.
 */
public interface CodeGeneratorService {

    /**
     * Next "{Period}-{Seq}" of a code type, e.g. "2611-001". Used as is by codes whose format
     * the caller builds, such as the order code.
     */
    String nextPeriodSeq(CodeType type);

    /** Next "{Prefix}-{Period}-{Seq}" of a code type with a prefix, e.g. "CR-2611-001". */
    String nextCode(CodeType type);

    /**
     * Generate shipment number in format SH-YYMM-NNN (GBR-CM-28, chk_delivery_shipment_format).
     */
    String generateShipmentNo();

    /**
     * Generate coating batch code in format (HC|AR)-YYMMDD-NN (GBR-CM-28, chk_coating_batch_code_format).
     */
    String generateCoatingBatchCode(String stageCode);

    /**
     * Generate warranty ticket code in format WT-YYMM-NNN (GBR-CM-28, chk_warranty_ticket_code_format).
     */
    String generateWarrantyTicketCode();

    /**
     * Generate warranty request code in format WR-YYMM-NNN (GBR-CM-28, chk_warranty_request_code_format).
     */
    String generateWarrantyRequestCode();

    /** Allocates a temporary dealer code in the current dealer-creation transaction. */
    String generateTemporaryDealerCode();

    /** Returns the next temporary dealer code for display without allocating it. */
    String previewTemporaryDealerCode();

    /**
     * Generate LensWare JOB number (e.g. J-90001).
     */
    String generateJobNo();
}
