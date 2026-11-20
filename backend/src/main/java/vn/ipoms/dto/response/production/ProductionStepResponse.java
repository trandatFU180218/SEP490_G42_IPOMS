package vn.ipoms.dto.response.production;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.production.ProductionStep;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionStepResponse {

    private Long id;
    private Long stageId;
    private Integer seq;
    private String name;
    private Integer stdMinutes;

    @JsonProperty("isQcStep")
    private boolean qcStep;

    @JsonProperty("isActive")
    private boolean active;

    private Integer version;

    public static ProductionStepResponse from(ProductionStep step) {
        if (step == null) return null;
        return ProductionStepResponse.builder()
                .id(step.getId())
                .stageId(step.getStage() != null ? step.getStage().getId() : null)
                .seq(step.getSeq())
                .name(step.getName())
                .stdMinutes(step.getStdMinutes())
                .qcStep(step.isQcStep())
                .active(step.isActive())
                .version(step.getVersion())
                .build();
    }
}
