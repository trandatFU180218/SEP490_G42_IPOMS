package vn.ipoms.dto.response.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.dto.response.production.JobStageResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DefectReportDetailResponse {

    private Long id;
    private String status;
    private String source;
    private String checkpoint;
    private String failLevel;
    private String qcRecommendation;
    private Long orderId;
    private String orderCode;
    private String priority;
    private Long itemId;
    private Long lensId;
    private String lensName;
    private String coatingName;
    private boolean skipArCoat;
    private Long jobId;
    private String jobNumber;
    private JobStageResponse jobStage;
    @Builder.Default
    private List<Long> routeStageIds = new ArrayList<>();
    private String eye;
    private NamedItem defectCode;
    private NamedItem originStage;
    private NamedItem responsible;
    private String description;
    private int photoCount;
    /** Files are read through GET /defect-reports/{id}/photos/{photoId}. */
    @Builder.Default
    private List<PhotoInfo> photos = new ArrayList<>();
    private String reportedBy;
    private LocalDateTime reportedAt;
    private String confirmedBy;
    private LocalDateTime confirmedAt;
    private DecisionInfo decision;

    private String blankCode;
    @Builder.Default
    private int reworkCount = 0;
    @Builder.Default
    private boolean arCoated = false;
    @Builder.Default
    private List<vn.ipoms.dto.response.production.JobPrescriptionEyeResponse> prescription = new ArrayList<>();
    @Builder.Default
    private List<InspectionInfo> inspections = new ArrayList<>();

    public record PhotoInfo(Long id, String fileName) {
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InspectionInfo {
        private String eye;
        private String checkpoint;
        private String result;
        private BigDecimal measuredSph;
        private BigDecimal measuredCyl;
        private Integer measuredAxis;
        private String remarks;
        private String inspectedBy;
        private LocalDateTime inspectedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NamedItem {
        private Long id;
        private String code;
        private String name;
        private String stageCode;
        private String stageName;
        private Long employeeId;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DecisionInfo {
        private String decision;
        private String eye;
        private NamedItem reworkStage;
        private String newJobNumber;
        private String newBlankCode;
        private String reason;
        private String decidedBy;
        private LocalDateTime decidedAt;
    }
}
