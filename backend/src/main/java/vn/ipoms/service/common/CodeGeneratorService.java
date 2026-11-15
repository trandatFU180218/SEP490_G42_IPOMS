package vn.ipoms.service.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public interface CodeGeneratorService {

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

    /**
     * Generate LensWare JOB number (e.g. J-90001).
     */
    String generateJobNo();
}
