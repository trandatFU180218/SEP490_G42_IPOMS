package vn.ipoms.dto.response.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStageResponse {

    private Long stageId;
    private Integer stageNo;
    private String stageName;
    private boolean batch;
    private Long setById;
    private String setByName;
    private LocalDateTime setAt;

    public static OrderStageResponse from(RxOrderStage stage) {
        if (stage == null) return null;
        return OrderStageResponse.builder()
                .stageId(stage.getStage().getId())
                .stageNo(stage.getStage().getStageNo())
                .stageName(stage.getStage().getName())
                .batch(stage.getStage().isBatch())
                .setById(stage.getSetBy() != null ? stage.getSetBy().getId() : null)
                .setByName(stage.getSetBy() != null ? stage.getSetBy().getUsername() : null)
                .setAt(stage.getSetAt())
                .build();
    }

    public static OrderStageResponse from(ProductionStage stage) {
        if (stage == null) return null;
        return OrderStageResponse.builder()
                .stageId(stage.getId())
                .stageNo(stage.getStageNo())
                .stageName(stage.getName())
                .batch(stage.isBatch())
                .build();
    }
}
