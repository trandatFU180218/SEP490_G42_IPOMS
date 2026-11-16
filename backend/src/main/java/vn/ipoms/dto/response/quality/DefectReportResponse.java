package vn.ipoms.dto.response.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.quality.DefectReport;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectReportResponse {

    private Long id;
    private Long jobId;
    private Long jobLensId;
    private Long qcInspectionId;
    private DefectSource source;
    private Long defectCodeId;
    private String defectCode;
    private String defectName;
    private Long responsibleStageId;
    private String responsibleStageName;
    private Long responsibleWorkerId;
    private String eye;
    private String qcRecommendation;
    private String description;
    private LocalDateTime reportedAt;

    public static DefectReportResponse from(DefectReport report) {
        if (report == null) return null;
        return DefectReportResponse.builder()
                .id(report.getId())
                .jobId(report.getProductionJob() != null ? report.getProductionJob().getId() : null)
                .jobLensId(null)
                .qcInspectionId(report.getQcInspection() != null ? report.getQcInspection().getId() : null)
                .source(report.getSource())
                .defectCodeId(report.getDefectCode() != null ? report.getDefectCode().getId() : null)
                .defectCode(report.getDefectCode() != null ? report.getDefectCode().getCode() : null)
                .defectName(report.getDefectCode() != null ? report.getDefectCode().getName() : null)
                .responsibleStageId(report.getResponsibleStage() != null ? report.getResponsibleStage().getId() : null)
                .responsibleStageName(report.getResponsibleStage() != null ? report.getResponsibleStage().getName() : null)
                .responsibleWorkerId(report.getResponsibleWorker() != null ? report.getResponsibleWorker().getId() : null)
                .eye(report.getEye())
                .qcRecommendation(report.getQcRecommendation())
                .description(report.getDescription())
                .reportedAt(report.getReportedAt())
                .build();
    }
}
