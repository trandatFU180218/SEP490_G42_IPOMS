package vn.ipoms.dto.response.warranty;

import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;

import java.time.LocalDateTime;

public record WarrantyTicketRequestRowResponse(
        Long id,
        String requestCode,
        LocalDateTime submittedAt,
        String submittedBy,
        Long orderItemId,
        String itemLabel,
        WarrantyEye eye,
        String defectGroup,
        WarrantyRequestStatus requestStatus,
        WarrantyProcessingStatus processingStatus,
        OldLensStatus oldLensStatus,
        WarrantyResult warrantyResult,
        String closeReason) {
}
