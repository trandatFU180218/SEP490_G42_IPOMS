package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.production.ProductionJob;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionJobResponse {

    private Long id;
    private Long orderItemId;
    private String jobNo;
    private Integer attemptNo;
    private AttemptType attemptType;
    private ProductionJobStatus status;
    private Long routeId;
    private String routeName;
    private Long approvedById;
    private LocalDateTime approvedAt;
    private java.util.List<StageExecutionResponse> stageExecutions;

    public static ProductionJobResponse from(ProductionJob job) {
        return from(job, null);
    }

    public static ProductionJobResponse from(ProductionJob job, java.util.List<vn.ipoms.entity.production.StageExecution> stageExecutions) {
        if (job == null) return null;
        ProductionJobResponse resp = ProductionJobResponse.builder()
                .id(job.getId())
                .orderItemId(job.getOrderItem() != null ? job.getOrderItem().getId() : null)
                .jobNo(job.getJobNo())
                .attemptNo(job.getAttemptNo())
                .attemptType(job.getAttemptType())
                .status(job.getStatus())
                .routeId(null)
                .routeName(null)
                .approvedById(job.getApprovedBy() != null ? job.getApprovedBy().getId() : null)
                .approvedAt(job.getApprovedAt())
                .build();
        if (stageExecutions != null) {
            resp.setStageExecutions(stageExecutions.stream().map(StageExecutionResponse::from).toList());
        }
        return resp;
    }
}
