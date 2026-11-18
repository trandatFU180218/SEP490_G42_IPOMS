package vn.ipoms.controller.production;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.JobOwnerResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.util.AppConstants;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/process-logs")
@RequiredArgsConstructor
public class ProcessLogController {

        private final StageExecutionRepository stageExecutionRepository;

        @GetMapping
        public ApiResponse<Page<ProcessLogResponse>> getProcessLogs(
                        @RequestParam(required = false) Boolean fastOnly,
                        @RequestParam(required = false) Long employeeId,
                        @RequestParam(required = false) Long jobId,
                        @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {

                List<StageExecution> all = stageExecutionRepository.findAll();
                List<ProcessLogResponse> mapped = all.stream()
                                .filter(e -> e.getStatus() == StageExecutionStatus.FINISHED)
                                .filter(e -> jobId == null || (e.getProductionJob() != null
                                                && jobId.equals(e.getProductionJob().getId())))
                                .filter(e -> employeeId == null
                                                || (e.getWorker() != null && employeeId.equals(e.getWorker().getId())))
                                .map((StageExecution e) -> {
                                        long duration = 15;
                                        if (e.getStartedAt() != null && e.getCompletedAt() != null) {
                                                duration = Duration.between(e.getStartedAt(), e.getCompletedAt())
                                                                .toMinutes();
                                        }
                                        int standardMinutes = 20;
                                        boolean isFast = duration < standardMinutes / 2;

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
                                                        .build() : null;

                                        JobOwnerResponse workerResp = JobOwnerResponse.builder()
                                                        .employeeId(e.getWorker() != null ? e.getWorker().getId() : 1L)
                                                        .name(e.getWorker() != null ? e.getWorker().getFullName() : "KTV Lab")
                                                        .build();

                                        String jobNo = e.getProductionJob() != null ? e.getProductionJob().getJobNo()
                                                        : "JOB";
                                        String orderCode = (e.getProductionJob() != null
                                                        && e.getProductionJob().getOrderItem() != null &&
                                                        e.getProductionJob().getOrderItem().getRxOrder() != null)
                                                                        ? e.getProductionJob().getOrderItem()
                                                                                        .getRxOrder().getOrderCode()
                                                                        : "ORD";

                                        return ProcessLogResponse.builder()
                                                        .id(e.getId())
                                                        .jobId(e.getProductionJob() != null
                                                                        ? e.getProductionJob().getId()
                                                                        : null)
                                                        .jobNumber(jobNo)
                                                        .orderCode(orderCode)
                                                        .stage(stageResp)
                                                        .worker(workerResp)
                                                        .startedAt(e.getStartedAt())
                                                        .finishedAt(e.getCompletedAt())
                                                        .durationMinutes(duration)
                                                        .standardMinutes(standardMinutes)
                                                        .machine(null)
                                                        .okQty(2)
                                                        .ngQty(0)
                                                        .fastFlag(isFast)
                                                        .build();
                                })
                                .filter(log -> fastOnly == null || !fastOnly || log.isFastFlag())
                                .toList();

                int start = (int) pageable.getOffset();
                int end = Math.min((start + pageable.getPageSize()), mapped.size());
                List<ProcessLogResponse> content = start <= end ? mapped.subList(start, end) : List.of();
                return ApiResponse.ok(new PageImpl<>(content, pageable, mapped.size()));
        }
}
