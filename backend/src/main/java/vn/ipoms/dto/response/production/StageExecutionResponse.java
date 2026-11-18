package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StageExecutionResponse {

    private Long id;
    private Long productionJobId;
    private Long stageId;
    private String stageName;
    private Integer seq;
    private StageExecutionStatus status;
    private boolean rework;
    private Long workerId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String stopReason;

    public static StageExecutionResponse from(StageExecution execution) {
        if (execution == null) return null;
        return StageExecutionResponse.builder()
                .id(execution.getId())
                .productionJobId(execution.getProductionJob() != null ? execution.getProductionJob().getId() : null)
                .stageId(execution.getStage() != null ? execution.getStage().getId() : null)
                .stageName(execution.getStage() != null ? execution.getStage().getName() : null)
                .seq(execution.getSeq())
                .status(execution.getStatus())
                .rework(execution.isRework())
                .workerId(execution.getWorker() != null ? execution.getWorker().getId() : null)
                .startedAt(execution.getStartedAt())
                .completedAt(execution.getCompletedAt())
                .stopReason(execution.getStopReason())
                .build();
    }
}
