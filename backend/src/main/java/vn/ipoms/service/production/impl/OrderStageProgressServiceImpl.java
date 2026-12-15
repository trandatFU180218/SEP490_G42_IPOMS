package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.OrderStageProgressService;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderStageProgressServiceImpl implements OrderStageProgressService {

    static final String NOT_STARTED = "NOT_STARTED";
    static final String IN_PROGRESS = "IN_PROGRESS";
    static final String DONE = "DONE";

    private final RxOrderStageRepository rxOrderStageRepository;
    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;

    @Override
    @Transactional(readOnly = true)
    public List<OrderStageResponse> getStageProgress(Long orderId) {
        List<RxOrderStage> stages = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(orderId);
        if (stages.isEmpty()) {
            return List.of();
        }

        // Active JOBs of the order; a replaced JOB (Remake) is inactive, a warranty Rework belongs to its request.
        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId).stream()
                .filter(ProductionJob::isJobActive)
                .filter(job -> job.getAttemptType() != AttemptType.WARRANTY_REMAKE)
                .sorted(Comparator.comparing(ProductionJob::getJobNo, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // Run shown per (JOB, stage): among the current runs of each eye (a Rework appends a row for its eye, the other
        // eye keeps its earlier run), the newest one not finished yet, else the newest. A stage is done only when
        // every eye's current run is finished. Without a one-eye Rework this is the newest run, as before.
        Map<Long, Map<Long, StageExecution>> latest = new HashMap<>();
        if (!jobs.isEmpty()) {
            Map<Long, List<StageExecution>> runsByJob = new HashMap<>();
            for (StageExecution execution : stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(
                    jobs.stream().map(ProductionJob::getId).toList())) {
                runsByJob.computeIfAbsent(execution.getProductionJob().getId(), id -> new ArrayList<>()).add(execution);
            }
            runsByJob.forEach((jobId, runs) -> {
                Map<Long, StageExecution> byStage = latest.computeIfAbsent(jobId, id -> new HashMap<>());
                for (StageExecution execution : StageExecutionPolicy.latestBySeq(runs)) {
                    StageExecution shown = byStage.get(execution.getStage().getId());
                    boolean open = execution.getStatus() != StageExecutionStatus.FINISHED;
                    boolean shownOpen = shown != null && shown.getStatus() != StageExecutionStatus.FINISHED;
                    if (shown == null || (open && !shownOpen) || (open == shownOpen)) {
                        byStage.put(execution.getStage().getId(), execution);
                    }
                }
            });
        }

        Map<Long, List<String>> eyesByJob = new HashMap<>();
        for (ProductionJob job : jobs) {
            eyesByJob.put(job.getId(), jobLensRepository.findByProductionJobId(job.getId()).stream()
                    .map(JobLens::getOrderEye)
                    .map(eye -> eye.getSide().name())
                    .sorted(Comparator.reverseOrder()) // R before L
                    .distinct()
                    .toList());
        }

        return stages.stream().map(orderStage -> {
            Long stageId = orderStage.getStage().getId();
            List<OrderStageResponse.StageJob> rows = jobs.stream()
                    .map(job -> toStageJob(job, latest.getOrDefault(job.getId(), Map.of()).get(stageId),
                            eyesByJob.getOrDefault(job.getId(), List.of())))
                    .toList();
            OrderStageResponse response = OrderStageResponse.from(orderStage);
            response.setJobs(rows);
            response.setProgress(progressOf(rows));
            return response;
        }).toList();
    }

    private OrderStageResponse.StageJob toStageJob(ProductionJob job, StageExecution execution, List<String> eyes) {
        return OrderStageResponse.StageJob.builder()
                .jobId(job.getId())
                .jobNumber(job.getJobNo())
                .itemId(job.getOrderItem() != null ? job.getOrderItem().getId() : null)
                .eyes(eyes)
                .status(execution == null ? StageExecutionStatus.NOT_STARTED.name() : execution.getStatus().name())
                .rework(execution != null && execution.isRework())
                .workerName(execution != null && execution.getWorker() != null ? execution.getWorker().getFullName() : null)
                .startedAt(execution != null ? execution.getStartedAt() : null)
                .completedAt(execution != null ? execution.getCompletedAt() : null)
                .build();
    }

    /** DONE when every JOB finished the stage, IN_PROGRESS when at least one started it, NOT_STARTED otherwise. */
    static String progressOf(List<OrderStageResponse.StageJob> rows) {
        if (rows.isEmpty()) {
            return NOT_STARTED;
        }
        if (rows.stream().allMatch(row -> StageExecutionStatus.FINISHED.name().equals(row.getStatus()))) {
            return DONE;
        }
        boolean started = rows.stream().anyMatch(row -> !StageExecutionStatus.NOT_STARTED.name().equals(row.getStatus()));
        return started ? IN_PROGRESS : NOT_STARTED;
    }
}
