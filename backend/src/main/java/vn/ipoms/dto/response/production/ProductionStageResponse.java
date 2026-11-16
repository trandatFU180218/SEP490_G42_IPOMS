package vn.ipoms.dto.response.production;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.production.ProductionStage;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionStageResponse {

    private Long id;
    private String stageCode;
    private String stageName;
    private Integer seqNo;
    private Integer standardMinutes;

    @JsonProperty("qcPoint")
    private boolean qcPoint;

    @JsonProperty("isBatch")
    private boolean isBatch;

    @JsonProperty("isBatchStage")
    private boolean isBatchStage;

    @JsonProperty("isQcStage")
    private boolean isQcStage;

    @JsonProperty("isActive")
    @Builder.Default
    private boolean active = true;

    private List<ProductionStepResponse> steps;

    public static ProductionStageResponse from(ProductionStage stage) {
        return from(stage, null);
    }

    public static ProductionStageResponse from(ProductionStage stage, List<ProductionStepResponse> steps) {
        if (stage == null) return null;
        String code = switch (stage.getStageNo()) {
            case 1 -> "PREPARATION";
            case 2 -> "SURFACE";
            case 3 -> "QC1";
            case 4 -> "HARD_COAT";
            case 5 -> "AR_COAT";
            case 6 -> "PRINTING";
            case 7 -> "QC2";
            case 8 -> "PACKING";
            default -> "STAGE_" + stage.getStageNo();
        };
        boolean qc = stage.getStageNo() == 3 || stage.getStageNo() == 7;
        return ProductionStageResponse.builder()
                .id(stage.getId())
                .stageCode(code)
                .stageName(stage.getName())
                .seqNo(stage.getStageNo())
                .standardMinutes(15)
                .qcPoint(qc)
                .isBatch(stage.isBatch())
                .isBatchStage(stage.isBatch())
                .isQcStage(qc)
                .active(true)
                .steps(steps)
                .build();
    }
}
