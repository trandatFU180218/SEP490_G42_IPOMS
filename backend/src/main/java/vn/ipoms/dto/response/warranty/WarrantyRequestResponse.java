package vn.ipoms.dto.response.warranty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarrantyRequestResponse {

    private Long id;
    private Long orderItemId;
    private String requestCode;
    private WarrantyEye eye;
    private WarrantyRequestStatus requestStatus;
    private WarrantyProcessingStatus processingStatus;
    private WarrantyResult warrantyResult;
    private Long defectGroupId;
    private String description;
    private OldLensStatus oldLensStatus;
    private String csRejectReason;
    private String qcConclusion;
    private String faultAttribution;
    private boolean agreedWithLabLeader;
    private LocalDateTime requestedAt;
    private LocalDateTime qcAt;
    private LocalDateTime releasedAt;
    private LocalDateTime closedAt;

    public static WarrantyRequestResponse from(WarrantyRequest request) {
        if (request == null) return null;
        return WarrantyRequestResponse.builder()
                .id(request.getId())
                .orderItemId(request.getOrderItem() != null ? request.getOrderItem().getId() : null)
                .requestCode(request.getRequestCode())
                .eye(request.getEye())
                .requestStatus(request.getRequestStatus())
                .processingStatus(request.getProcessingStatus())
                .warrantyResult(request.getWarrantyResult())
                .defectGroupId(request.getDefectGroup() != null ? request.getDefectGroup().getId() : null)
                .description(request.getDescription())
                .oldLensStatus(request.getOldLensStatus())
                .csRejectReason(request.getCsRejectReason())
                .qcConclusion(request.getQcConclusion())
                .faultAttribution(request.getFaultAttribution())
                .agreedWithLabLeader(request.isAgreedWithLabLeader())
                .requestedAt(request.getRequestedAt())
                .qcAt(request.getQcAt())
                .releasedAt(request.getReleasedAt())
                .closedAt(request.getClosedAt())
                .build();
    }
}
