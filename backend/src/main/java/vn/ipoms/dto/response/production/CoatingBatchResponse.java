package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.production.CoatingBatch;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoatingBatchResponse {

    private Long id;
    private String batchCode;
    private Long stageId;
    private String stageName;
    private Long workerId;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public static CoatingBatchResponse from(CoatingBatch batch) {
        if (batch == null) return null;
        return CoatingBatchResponse.builder()
                .id(batch.getId())
                .batchCode(batch.getBatchCode())
                .stageId(batch.getStage() != null ? batch.getStage().getId() : null)
                .stageName(batch.getStage() != null ? batch.getStage().getName() : null)
                .workerId(batch.getWorker() != null ? batch.getWorker().getId() : null)
                .startedAt(batch.getStartedAt())
                .completedAt(batch.getCompletedAt())
                .build();
    }
}
