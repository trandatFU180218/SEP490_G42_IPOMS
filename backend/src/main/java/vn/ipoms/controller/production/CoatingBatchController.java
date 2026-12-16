package vn.ipoms.controller.production;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.production.CreateCoatingBatchRequest;
import vn.ipoms.dto.response.production.CoatingBatchResponse;
import vn.ipoms.dto.response.production.StageExecutionResponse;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.production.CoatingBatchService;
import vn.ipoms.util.AppConstants;

import java.util.List;
import java.util.stream.Collectors;

@Tag(name = "Coating Batches", description = "Grouping of stage executions into coating batches")
@RestController
@RequestMapping(AppConstants.API_V1 + "/coating-batches")
@PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'ADMIN')")
@RequiredArgsConstructor
public class CoatingBatchController {

    private final CoatingBatchService coatingBatchService;

    @Operation(summary = "Create a coating batch")
    @PostMapping
    public ApiResponse<CoatingBatchResponse> createBatch(@Valid @RequestBody CreateCoatingBatchRequest request) {
        CoatingBatch batch = coatingBatchService.createBatch(
                request.getStageCode(),
                request.getStageId(),
                request.getWorkerId()
        );
        return ApiResponse.ok(CoatingBatchResponse.from(batch));
    }

    @Operation(summary = "Add a stage execution to a batch")
    @PostMapping("/{batchId}/add-execution/{executionId}")
    public ApiResponse<StageExecutionResponse> addExecutionToBatch(
            @PathVariable Long batchId,
            @PathVariable Long executionId) {
        StageExecution exec = coatingBatchService.addExecutionToBatch(batchId, executionId);
        return ApiResponse.ok(StageExecutionResponse.from(exec));
    }

    @Operation(summary = "Complete a coating batch",
            description = "The completing worker is taken from the signed-in user.")
    @PostMapping("/{batchId}/complete")
    public ApiResponse<CoatingBatchResponse> completeBatch(
            @PathVariable Long batchId) {
        // The worker who completes is the one signed in, never an id sent by the caller (GBR-WK-01).
        Long workerId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        CoatingBatch batch = coatingBatchService.completeBatch(batchId, workerId);
        return ApiResponse.ok(CoatingBatchResponse.from(batch));
    }

    @Operation(summary = "List coating batches (paged)")
    @GetMapping
    public ApiResponse<Page<CoatingBatchResponse>> listBatches(Pageable pageable) {
        Page<CoatingBatchResponse> page = coatingBatchService.listBatches(pageable)
                .map(CoatingBatchResponse::from);
        return ApiResponse.ok(page);
    }

    @Operation(summary = "List stage executions in a batch")
    @GetMapping("/{batchId}/executions")
    public ApiResponse<List<StageExecutionResponse>> getBatchExecutions(@PathVariable Long batchId) {
        List<StageExecutionResponse> list = coatingBatchService.getBatchExecutions(batchId).stream()
                .map(StageExecutionResponse::from)
                .collect(Collectors.toList());
        return ApiResponse.ok(list);
    }
}
