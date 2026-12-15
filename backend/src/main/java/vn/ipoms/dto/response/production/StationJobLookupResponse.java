package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StationJobLookupResponse {

    private Long jobId;
    private String jobNo;
    private Integer attemptNo;
    private AttemptType attemptType;
    private ProductionJobStatus jobStatus;

    // Order info
    private Long orderId;
    private String orderCode;
    private String lwCode;
    private String customerName;
    private String dealerName;

    // Order Item info
    private Long orderItemId;
    private String productName;
    private String coatingName;
    private PairType pairType;
    private Integer quantity;

    // Lenses (OD / OS physical parameters & blank)
    private List<StationLensDetailResponse> lenses;

    // Stage executions sequence
    private List<StageExecutionResponse> stages;

    // Current pending / active stage execution to work on
    private Long currentStageExecutionId;
    private Long currentStageId;
    private Integer currentStageNo;
    private String currentStageName;
    private StageExecutionStatus currentStageStatus;

    public static StationJobLookupResponse from(
            ProductionJob job,
            List<StationLensDetailResponse> lenses,
            List<StageExecution> stages) {
        if (job == null) return null;

        OrderItem item = job.getOrderItem();
        RxOrder order = item != null ? item.getRxOrder() : null;

        // Determine current actionable stage from latest execution per seq (first in-process, or first not-started)
        List<StageExecution> latestStages = StageExecutionPolicy.latestBySeq(stages);
        StageExecution currentExec = latestStages.stream()
                .filter(s -> s.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .orElseGet(() -> latestStages.stream()
                        .filter(s -> s.getStatus() == StageExecutionStatus.NOT_STARTED)
                        .findFirst()
                        .orElse(null));

        List<StageExecutionResponse> stageResponses = latestStages.stream()
                .map(StageExecutionResponse::from)
                .toList();

        return StationJobLookupResponse.builder()
                .jobId(job.getId())
                .jobNo(job.getJobNo())
                .attemptNo(job.getAttemptNo())
                .attemptType(job.getAttemptType())
                .jobStatus(job.getStatus())
                .orderId(order != null ? order.getId() : null)
                .orderCode(order != null ? order.getOrderCode() : null)
                .lwCode((order != null && order.getItems() != null && !order.getItems().isEmpty() && order.getItems().get(0).getLensProduct() != null) ? order.getItems().get(0).getLensProduct().getLwCode() : null)
                .customerName(order != null ? order.getCustomerName() : null)
                .dealerName(order != null && order.getDealer() != null ? order.getDealer().getName() : null)
                .orderItemId(item != null ? item.getId() : null)
                .productName(item != null && item.getLensProduct() != null ? item.getLensProduct().getNameDaisy() : null)
                .coatingName(item != null && item.getLensProduct() != null && item.getLensProduct().getCoating() != null
                        ? item.getLensProduct().getCoating().getName() : null)
                .pairType(item != null ? item.getPairType() : null)
                .quantity(item != null ? item.getQuantity() : null)
                .lenses(lenses)
                .stages(stageResponses)
                .currentStageExecutionId(currentExec != null ? currentExec.getId() : null)
                .currentStageId(currentExec != null ? currentExec.getStage().getId() : null)
                .currentStageNo(currentExec != null ? currentExec.getStage().getStageNo() : null)
                .currentStageName(currentExec != null ? currentExec.getStage().getName() : null)
                .currentStageStatus(currentExec != null ? currentExec.getStatus() : null)
                .build();
    }
}
