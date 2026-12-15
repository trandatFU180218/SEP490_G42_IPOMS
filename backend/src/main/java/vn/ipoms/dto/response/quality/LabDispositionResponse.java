package vn.ipoms.dto.response.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.quality.LabDisposition;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabDispositionResponse {

    private Long id;
    private Long defectReportId;
    private DispositionDecision decision;
    private String eye;
    private Long returnStageId;
    private String returnStageName;
    private Long remakeJobId;
    private String reason;
    private Long decidedById;
    private LocalDateTime decidedAt;

    public static LabDispositionResponse from(LabDisposition disposition) {
        if (disposition == null) return null;
        return LabDispositionResponse.builder()
                .id(disposition.getId())
                .defectReportId(disposition.getDefectReport() != null ? disposition.getDefectReport().getId() : null)
                .decision(disposition.getDecision())
                .eye(disposition.getEye())
                .returnStageId(disposition.getReturnStage() != null ? disposition.getReturnStage().getId() : null)
                .returnStageName(disposition.getReturnStage() != null ? disposition.getReturnStage().getName() : null)
                .remakeJobId(disposition.getRemakeJob() != null ? disposition.getRemakeJob().getId() : null)
                .reason(disposition.getReason())
                .decidedById(disposition.getDecidedBy() != null ? disposition.getDecidedBy().getId() : null)
                .decidedAt(disposition.getDecidedAt())
                .build();
    }
}
