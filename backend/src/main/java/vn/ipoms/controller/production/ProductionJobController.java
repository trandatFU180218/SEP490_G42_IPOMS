package vn.ipoms.controller.production;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.production.CreateProductionJobRequest;
import vn.ipoms.dto.request.production.CreateRemakeJobRequest;
import vn.ipoms.dto.response.production.ProductionJobResponse;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@Tag(name = "Production Jobs", description = "Production job creation, remakes and lookup")
@RestController
@RequestMapping(AppConstants.API_V1 + "/production-jobs")
@PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER', 'ADMIN')")
@RequiredArgsConstructor
public class ProductionJobController {

    private final ProductionJobService productionJobService;

    @Operation(summary = "List production jobs (paged)",
            description = "`keyword` matches job number, order code or customer name (case-insensitive).")
    @GetMapping
    public ApiResponse<Page<ProductionJobResponse>> getJobs(
            @RequestParam(required = false) ProductionJobStatus status,
            @RequestParam(required = false) AttemptType attemptType,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "approvedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<ProductionJob> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (attemptType != null) {
                predicates.add(cb.equal(root.get("attemptType"), attemptType));
            }
            if (orderId != null) {
                predicates.add(cb.equal(root.get("orderItem").get("rxOrder").get("id"), orderId));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("jobNo")), pattern),
                        cb.like(cb.lower(root.get("orderItem").get("rxOrder").get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("orderItem").get("rxOrder").get("customerName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Page<ProductionJobResponse> page = productionJobService.searchJobs(spec, pageable)
                .map(job -> ProductionJobResponse.from(job, null));
        return ApiResponse.ok(page);
    }

    @Operation(summary = "Create a production job for an order item")
    @PostMapping
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionJobResponse> createJob(@Valid @RequestBody CreateProductionJobRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        ProductionJob job = productionJobService.approveAndCreateJob(
                request.getOrderItemId(),
                request.getJobNo(),
                request.getRouteId(),
                request.getStageIds(),
                userId
        );
        List<StageExecution> executions = productionJobService.getJobStageExecutions(job.getId());
        return ApiResponse.ok(ProductionJobResponse.from(job, executions));
    }

    @Operation(summary = "List all production stages")
    @GetMapping("/stages")
    public ApiResponse<List<ProductionStage>> getAllStages() {
        return ApiResponse.ok(productionJobService.getAllStages());
    }

    @Operation(summary = "Create a remake of a production job")
    @PostMapping("/{id}/remake")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionJobResponse> createRemakeJob(
            @PathVariable Long id,
            @Valid @RequestBody CreateRemakeJobRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        ProductionJob job = productionJobService.createRemakeJob(id, request.getJobNo(), userId);
        List<StageExecution> executions = productionJobService.getJobStageExecutions(job.getId());
        return ApiResponse.ok(ProductionJobResponse.from(job, executions));
    }

    @Operation(summary = "Get production job with its stage executions")
    @GetMapping("/{id}")
    public ApiResponse<ProductionJobResponse> getJobDetail(@PathVariable Long id) {
        ProductionJob job = productionJobService.getJobDetail(id);
        List<StageExecution> executions = productionJobService.getJobStageExecutions(job.getId());
        return ApiResponse.ok(ProductionJobResponse.from(job, executions));
    }
}
