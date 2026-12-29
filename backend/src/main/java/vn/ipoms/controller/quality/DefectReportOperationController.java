package vn.ipoms.controller.quality;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.quality.DispositionRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.LabDispositionService;
import vn.ipoms.util.AppConstants;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Defect Reports", description = "Defect report lookup and Lab Leader disposition")
@RestController
@RequestMapping(AppConstants.API_V1 + "/defect-reports")
@RequiredArgsConstructor
public class DefectReportOperationController {

    private final DefectReportService defectReportService;
    private final LabDispositionService labDispositionService;

    @Operation(summary = "List defect reports (paged, filterable)")
    @GetMapping
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'QC', 'WORKER', 'ADMIN')")
    public ApiResponse<Page<DefectReportDetailResponse>> getDefectReports(
            @RequestParam(required = false) List<String> statusCodes,
            @RequestParam(required = false) String decision,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long jobId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(defectReportService.getDefectReports(
                statusCodes, decision, keyword, jobId, ProductionPageHelper.clamp(pageable)));
    }

    @Operation(summary = "Get defect report by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'QC', 'WORKER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> getDefectReportDetail(@PathVariable Long id) {
        return ApiResponse.ok(defectReportService.getDefectReportDetail(id));
    }

    /** File of one defect photo, shown inline (UC-QC-04); same roles as the report detail. */
    @Operation(summary = "Get a photo of a defect report")
    @GetMapping("/{id}/photos/{photoId}")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'QC', 'WORKER', 'ADMIN')")
    public ResponseEntity<Resource> getPhoto(@PathVariable Long id, @PathVariable Long photoId) {
        OrderPhotoFile photo = defectReportService.getPhoto(id, photoId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.mimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(photo.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(photo.resource());
    }

    @Operation(summary = "Decide the disposition of a defect report",
            description = "`decision`: `REMAKE` or `NEW_BLANK` creates a remake on the LensWare `jobNumber` the Lab Leader records (required, 400 when blank); `REWORK` or `SAME_LENS` sends the lens back to a stage; `REJECTED` or `CANCELLED` rejects it. Any other value is refused.")
    @PostMapping("/{id}/disposition")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<DefectReportDetailResponse> decideDisposition(
            @PathVariable Long id,
            @Valid @RequestBody DispositionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        String dec = request.getDecision();
        if ("NEW_BLANK".equalsIgnoreCase(dec) || "REMAKE".equalsIgnoreCase(dec)) {
            labDispositionService.executeRemake(id, request.getJobNumber(), request.getBlankId(), request.getStageIds(),
                    request.getEye(), request.getReason(), userId);
        } else if ("SAME_LENS".equalsIgnoreCase(dec) || "REWORK".equalsIgnoreCase(dec)) {
            Long returnStageId = request.getReworkStageId() != null ? request.getReworkStageId() : 2L;
            labDispositionService.executeRework(id, returnStageId, request.getEye(), request.getReason(), userId);
        } else if ("CANCELLED".equalsIgnoreCase(dec) || "REJECTED".equalsIgnoreCase(dec)) {
            labDispositionService.executeReject(id, request.getEye(), request.getReason(), userId);
        } else {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Unsupported disposition decision");
        }
        return ApiResponse.ok(defectReportService.getDefectReportDetail(id));
    }
}
