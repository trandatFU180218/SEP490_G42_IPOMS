package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.JobOwnerResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.ProcessLogService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProcessLogServiceImpl implements ProcessLogService {

    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<ProcessLogResponse> getProcessLogs(
            Boolean fastOnly,
            Long employeeId,
            Long jobId,
            LocalDate from,
            LocalDate to,
            Pageable pageable) {

        Pageable clamped = ProductionPageHelper.clamp(pageable);
        LocalDateTime fromStart = from != null ? from.atStartOfDay() : null;
        LocalDateTime toExclusive = to != null ? to.plusDays(1).atStartOfDay() : null;

        Page<StageExecution> page = stageExecutionRepository.searchProcessLogs(
                Boolean.TRUE.equals(fastOnly),
                employeeId,
                jobId,
                fromStart,
                toExclusive,
                ProductionPageHelper.unsorted(clamped));

        List<StageExecution> rows = page.getContent();
        if (rows.isEmpty()) {
            return new PageImpl<>(List.of(), clamped, page.getTotalElements());
        }

        Map<Long, Integer> lensCountByJobId = loadLensCountsByJob(rows);
        List<ProcessLogResponse> responses = new ArrayList<>(rows.size());
        for (StageExecution exec : rows) {
            responses.add(mapToResponse(exec, lensCountByJobId));
        }

        return new PageImpl<>(responses, clamped, page.getTotalElements());
    }

    private Map<Long, Integer> loadLensCountsByJob(List<StageExecution> rows) {
        Set<Long> jobIds = new LinkedHashSet<>();
        for (StageExecution exec : rows) {
            if (exec.getProductionJob() != null && exec.getProductionJob().getId() != null) {
                jobIds.add(exec.getProductionJob().getId());
            }
        }
        Map<Long, Integer> counts = new HashMap<>();
        if (jobIds.isEmpty()) {
            return counts;
        }
        for (Object[] row : jobLensRepository.countByProductionJobIdIn(jobIds)) {
            Long jId = (Long) row[0];
            Number count = (Number) row[1];
            counts.put(jId, count != null ? count.intValue() : 0);
        }
        return counts;
    }

    private ProcessLogResponse mapToResponse(StageExecution exec, Map<Long, Integer> lensCountByJobId) {
        long duration = 0L;
        if (exec.getStartedAt() != null && exec.getCompletedAt() != null) {
            duration = Duration.between(exec.getStartedAt(), exec.getCompletedAt()).toMinutes();
        }
        // Read what was stored at completion; never recomputed, so an SC-18 change leaves past runs as they were.
        Integer standardMinutes = exec.getStdMinutesApplied();
        boolean isFast = exec.getStatus() == StageExecutionStatus.FINISHED && exec.isFlagged();

        JobStageResponse stageResp = null;
        if (exec.getStage() != null) {
            stageResp = JobStageResponse.builder()
                    .id(exec.getStage().getId())
                    .stageCode(ProductionPageHelper.resolveStageCode(exec.getStage()))
                    .stageName(exec.getStage().getName())
                    .seqNo(exec.getSeq())
                    .stageNo(exec.getStage().getStageNo())
                    .build();
        }

        JobOwnerResponse workerResp = null;
        if (exec.getWorker() != null) {
            workerResp = JobOwnerResponse.builder()
                    .employeeId(exec.getWorker().getId())
                    .name(exec.getWorker().getFullName())
                    .build();
        }

        ProductionJob job = exec.getProductionJob();
        Long jobId = job != null ? job.getId() : null;
        String jobNo = job != null ? job.getJobNo() : null;
        String orderCode = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null)
                ? job.getOrderItem().getRxOrder().getOrderCode()
                : null;

        int lensCount = jobId != null ? lensCountByJobId.getOrDefault(jobId, 2) : 2;
        if (lensCount == 0) {
            lensCount = 2;
        }
        int processedCount = StageExecutionPolicy.eyeCount(exec, lensCount);
        int okQty = exec.getStatus() == StageExecutionStatus.FINISHED ? processedCount : 0;
        int ngQty = (exec.getNgQty() != null && exec.getNgQty() > 0)
                ? exec.getNgQty()
                : (exec.getStatus() == StageExecutionStatus.STOPPED ? 1 : 0);

        return ProcessLogResponse.builder()
                .id(exec.getId())
                .jobId(jobId)
                .jobNumber(jobNo)
                .orderCode(orderCode)
                .stage(stageResp)
                .eye(exec.getEye())
                .worker(workerResp)
                .startedAt(exec.getStartedAt())
                .finishedAt(exec.getCompletedAt())
                .durationMinutes(duration)
                .standardMinutes(standardMinutes)
                .machine(null)
                .okQty(okQty)
                .ngQty(ngQty)
                .fastFlag(isFast)
                .isRework(exec.isRework())
                .status(exec.getStatus() != null ? exec.getStatus().name() : null)
                .stopReason(exec.getStopReason())
                .build();
    }
}
