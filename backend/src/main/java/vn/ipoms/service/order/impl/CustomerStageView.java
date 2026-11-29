package vn.ipoms.service.order.impl;

import java.util.List;

import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.entity.enums.StageExecutionStatus;

/**
 * The stage progress a Dealer / Branch may receive: the stage name and its status for each lens pair, nothing else
 * (user decision 30/11). It builds new objects, so a field added to the factory view later stays hidden by default.
 * A stopped stage shows as running: defects and reworks are internal.
 */
public final class CustomerStageView {

    private CustomerStageView() {
    }

    public static List<OrderStageResponse> of(List<OrderStageResponse> stages) {
        return stages.stream()
                .map(stage -> OrderStageResponse.builder()
                        .stageId(stage.getStageId())
                        .stageNo(stage.getStageNo())
                        .stageName(stage.getStageName())
                        .jobs(stage.getJobs() == null ? List.of() : stage.getJobs().stream()
                                .map(CustomerStageView::row)
                                .toList())
                        .build())
                .toList();
    }

    private static OrderStageResponse.StageJob row(OrderStageResponse.StageJob job) {
        String stopped = StageExecutionStatus.STOPPED.name();
        return OrderStageResponse.StageJob.builder()
                .itemId(job.getItemId())
                .status(stopped.equals(job.getStatus()) ? StageExecutionStatus.IN_PROCESS.name() : job.getStatus())
                .build();
    }
}
