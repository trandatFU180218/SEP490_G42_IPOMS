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
        String name = stage.getName() != null ? stage.getName().trim() : "";
        String code;
        boolean qc = false;
        if ("QC1".equalsIgnoreCase(name)) {
            code = "QC1";
            qc = true;
        } else if ("QC2".equalsIgnoreCase(name)) {
            code = "QC2";
            qc = true;
        } else if ("Preparation".equalsIgnoreCase(name)) {
            code = "PREPARATION";
        } else if ("Surface".equalsIgnoreCase(name)) {
            code = "SURFACE";
        } else if ("Hard Coat".equalsIgnoreCase(name)) {
            code = "HARD_COAT";
        } else if ("AR Coat".equalsIgnoreCase(name)) {
            code = "AR_COAT";
        } else if ("Printing & Packing".equalsIgnoreCase(name) || "Printing and Packing".equalsIgnoreCase(name)) {
            code = "PRINTING_PACKING";
        } else if ("Printing".equalsIgnoreCase(name)) {
            code = "PRINTING";
        } else if ("Packing".equalsIgnoreCase(name)) {
            code = "PACKING";
        } else {
            code = switch (stage.getStageNo()) {
                case 1 -> "PREPARATION";
                case 2 -> "SURFACE";
                case 3 -> "HARD_COAT";
                case 4 -> "AR_COAT";
                case 5 -> "PRINTING_PACKING";
                default -> "STAGE_" + stage.getStageNo();
            };
        }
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
