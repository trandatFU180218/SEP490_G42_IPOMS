package vn.ipoms.dto.response.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;

import java.time.LocalDateTime;
import java.util.List;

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

    /**
     * Progress of the order's active JOBs at this stage (Lab Leader order detail, UC-LL-02): NOT_STARTED, IN_PROGRESS
     * or DONE. Null where progress is not loaded. No price or dealer data (GBR-05).
     */
    private String progress;
    /** One row per active JOB of the order: its latest execution of this stage. */
    private List<StageJob> jobs;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StageJob {
        private Long jobId;
        private String jobNumber;
        /** Lens pair (order_item) of the JOB, so the order detail can show the progress of each pair. */
        private Long itemId;
        /** R / L lenses of the JOB. */
        private List<String> eyes;
        /** stage_execution.status (NOT_STARTED, IN_PROCESS, FINISHED, STOPPED); NOT_STARTED when no execution yet. */
        private String status;
        private boolean rework;
        private String workerName;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
    }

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
