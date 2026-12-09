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
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.ProcessLogService;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
            String from,
            String to,
            Pageable pageable) {

        List<StageExecution> all = stageExecutionRepository.findAll();
        List<ProcessLogResponse> mapped = all.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.FINISHED || e.getStatus() == StageExecutionStatus.STOPPED)
                .filter(e -> jobId == null || (e.getProductionJob() != null && jobId.equals(e.getProductionJob().getId())))
                .filter(e -> employeeId == null || (e.getWorker() != null && employeeId.equals(e.getWorker().getId())))
                .filter(e -> {
                    if (from != null && !from.isBlank() && e.getCompletedAt() != null) {
                        try {
                            LocalDate fromDate = LocalDate.parse(from.trim().substring(0, 10));
                            if (e.getCompletedAt().toLocalDate().isBefore(fromDate)) return false;
                        } catch (Exception ignored) {}
                    }
                    if (to != null && !to.isBlank() && e.getCompletedAt() != null) {
                        try {
                            LocalDate toDate = LocalDate.parse(to.trim().substring(0, 10));
                            if (e.getCompletedAt().toLocalDate().isAfter(toDate)) return false;
                        } catch (Exception ignored) {}
                    }
                    return true;
                })
                .sorted((a, b) -> {
                    LocalDateTime timeA = a.getCompletedAt() != null ? a.getCompletedAt() : a.getStartedAt();
                    LocalDateTime timeB = b.getCompletedAt() != null ? b.getCompletedAt() : b.getStartedAt();
                    if (timeA != null && timeB != null) {
                        return timeB.compareTo(timeA);
                    }
                    return Long.compare(b.getId() != null ? b.getId() : 0, a.getId() != null ? a.getId() : 0);
                })
                .map(this::mapToResponse)
                .filter(log -> fastOnly == null || !fastOnly || log.isFastFlag())
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), mapped.size());
        List<ProcessLogResponse> content = start <= end ? mapped.subList(start, end) : List.of();
        return new PageImpl<>(content, pageable, mapped.size());
    }

    private ProcessLogResponse mapToResponse(StageExecution e) {
        long duration = 15;
        if (e.getStartedAt() != null && e.getCompletedAt() != null) {
            duration = Duration.between(e.getStartedAt(), e.getCompletedAt()).toMinutes();
        }
        int standardMinutes = StageExecutionPolicy.standardMinutes(e);
        boolean isFast = StageExecutionPolicy.isFastFinish(e)
                || (e.getStatus() == StageExecutionStatus.FINISHED
                    && (e.getStartedAt() == null || e.getCompletedAt() == null)
                    && (duration < standardMinutes / 2));

        String stageCode = e.getStage() != null ? switch (e.getStage().getStageNo()) {
            case 1 -> "PREPARATION";
            case 2 -> "SURFACE";
            case 3 -> "QC1";
            case 4 -> "HARD_COAT";
            case 5 -> "AR_COAT";
            case 6 -> "PRINTING";
            case 7 -> "QC2";
            case 8 -> "PACKING";
            default -> "STAGE_" + e.getStage().getStageNo();
        } : "PREPARATION";

        JobStageResponse stageResp = e.getStage() != null ? JobStageResponse.builder()
                .id(e.getStage().getId())
                .stageCode(stageCode)
                .stageName(e.getStage().getName())
                .seqNo(e.getSeq())
                .stageNo(e.getStage().getStageNo())
                .build() : null;

        JobOwnerResponse workerResp = JobOwnerResponse.builder()
                .employeeId(e.getWorker() != null ? e.getWorker().getId() : 1L)
                .name(e.getWorker() != null ? e.getWorker().getFullName() : "KTV Lab")
                .build();

        String jobNo = e.getProductionJob() != null ? e.getProductionJob().getJobNo() : "JOB";
        String orderCode = (e.getProductionJob() != null
                && e.getProductionJob().getOrderItem() != null
                && e.getProductionJob().getOrderItem().getRxOrder() != null)
                ? e.getProductionJob().getOrderItem().getRxOrder().getOrderCode()
                : "ORD";

        int lensCount = (e.getProductionJob() != null)
                ? jobLensRepository.findByProductionJobId(e.getProductionJob().getId()).size()
                : 2;
        if (lensCount == 0) lensCount = 2;
        int processedCount = StageExecutionPolicy.eyeCount(e, lensCount);

        int okQty = (e.getStatus() == StageExecutionStatus.FINISHED) ? processedCount : 0;
        int ngQty = (e.getNgQty() != null && e.getNgQty() > 0)
                ? e.getNgQty()
                : ((e.getStatus() == StageExecutionStatus.STOPPED) ? 1 : 0);

        return ProcessLogResponse.builder()
                .id(e.getId())
                .jobId(e.getProductionJob() != null ? e.getProductionJob().getId() : null)
                .jobNumber(jobNo)
                .orderCode(orderCode)
                .stage(stageResp)
                .worker(workerResp)
                .startedAt(e.getStartedAt())
                .finishedAt(e.getCompletedAt())
                .durationMinutes(duration)
                .standardMinutes(standardMinutes)
                .machine(null)
                .okQty(okQty)
                .ngQty(ngQty)
                .fastFlag(isFast)
                .isRework(e.isRework())
                .status(e.getStatus() != null ? e.getStatus().name() : null)
                .stopReason(e.getStopReason())
                .build();
    }
}
