package vn.ipoms.controller.production;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.production.HoldStageRequest;
import vn.ipoms.dto.request.production.StationScanRequest;
import vn.ipoms.dto.response.production.StageExecutionResponse;
import vn.ipoms.dto.response.production.StationJobLookupResponse;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/station")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
public class WorkerStationController {

    private final WorkerStationService workerStationService;

    @GetMapping("/lookup")
    public ApiResponse<StationJobLookupResponse> lookupJob(@RequestParam String jobNo) {
        StationJobLookupResponse resp = workerStationService.lookupByJobNo(jobNo);
        return ApiResponse.ok(resp);
    }

    @GetMapping("/queue")
    public ApiResponse<List<StageExecutionResponse>> getQueue(@RequestParam Long stageId) {
        List<StageExecution> queue = workerStationService.getStationQueue(stageId);
        List<StageExecutionResponse> resp = queue.stream().map(StageExecutionResponse::from).toList();
        return ApiResponse.ok(resp);
    }

    @PostMapping("/start")
    public ApiResponse<StageExecutionResponse> startStage(@Valid @RequestBody StationScanRequest request) {
        StageExecution exec = workerStationService.scanStartStage(request.getStageExecutionId(), request.getWorkerId());
        return ApiResponse.ok(StageExecutionResponse.from(exec));
    }

    @PostMapping("/finish")
    public ApiResponse<StageExecutionResponse> finishStage(@Valid @RequestBody StationScanRequest request) {
        StageExecution exec = workerStationService.scanFinishStage(request.getStageExecutionId(), signedInUserId());
        return ApiResponse.ok(StageExecutionResponse.from(exec));
    }

    @PostMapping("/hold")
    public ApiResponse<StageExecutionResponse> holdStage(@Valid @RequestBody HoldStageRequest request) {
        StageExecution exec = workerStationService.holdJobStage(
                request.getStageExecutionId(),
                request.getStopReason(),
                request.getWorkerId()
        );
        return ApiResponse.ok(StageExecutionResponse.from(exec));
    }

    /** The worker who completes is the one signed in at the station, never an id sent by the caller (GBR-WK-01). */
    private static Long signedInUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    @PostMapping("/mark-ready/{jobLensId}")
    public ApiResponse<Void> markLensReady(@PathVariable Long jobLensId) {
        workerStationService.markLensReadyToDelivery(jobLensId);
        return ApiResponse.ok(null);
    }
}
