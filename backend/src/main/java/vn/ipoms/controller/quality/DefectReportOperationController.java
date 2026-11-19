package vn.ipoms.controller.quality;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.quality.ConfirmDefectRequest;
import vn.ipoms.dto.request.quality.DismissDefectRequest;
import vn.ipoms.dto.request.quality.DispositionRequest;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.LabDispositionService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/defect-reports")
@RequiredArgsConstructor
public class DefectReportOperationController {

    private final DefectReportService defectReportService;
    private final LabDispositionService labDispositionService;

    @GetMapping
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'QC', 'WORKER', 'ADMIN')")
    public ApiResponse<Page<DefectReportDetailResponse>> getDefectReports(
            @RequestParam(required = false) String statusCodes,
            @RequestParam(required = false) String decision,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long jobId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(defectReportService.getDefectReports(statusCodes, decision, keyword, jobId, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'QC', 'WORKER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> getDefectReportDetail(@PathVariable Long id) {
        return ApiResponse.ok(defectReportService.getDefectReportDetail(id));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> confirmDefect(
            @PathVariable Long id,
            @RequestBody ConfirmDefectRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        return ApiResponse.ok(defectReportService.confirmDefect(id, request, userId));
    }

    @PostMapping("/{id}/dismiss")
    @PreAuthorize("hasAnyRole('QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> dismissDefect(
            @PathVariable Long id,
            @RequestBody(required = false) DismissDefectRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        return ApiResponse.ok(defectReportService.dismissDefect(id, request, userId));
    }

    @PostMapping("/{id}/disposition")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> decideDisposition(
            @PathVariable Long id,
            @RequestBody DispositionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        String dec = request.getDecision();
        if ("NEW_BLANK".equalsIgnoreCase(dec) || "REMAKE".equalsIgnoreCase(dec)) {
            String newJobNo = request.getJobNumber() != null && !request.getJobNumber().isBlank()
                    ? request.getJobNumber() : "RMK-" + System.currentTimeMillis() % 100000;
            labDispositionService.executeRemake(id, newJobNo, request.getBlankId(), request.getStageIds(), request.getReason(), userId);
        } else if ("SAME_LENS".equalsIgnoreCase(dec) || "REWORK".equalsIgnoreCase(dec)) {
            Long returnStageId = request.getReworkStageId() != null ? request.getReworkStageId() : 2L;
            labDispositionService.executeRework(id, returnStageId, request.getReason(), userId);
        } else {
            labDispositionService.executeReject(id, request.getReason(), userId);
        }
        return ApiResponse.ok(defectReportService.getDefectReportDetail(id));
    }
}
