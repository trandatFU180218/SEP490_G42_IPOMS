package vn.ipoms.controller.production;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@Tag(name = "Jobs", description = "Worker and QC operations on jobs")
@RestController
@RequestMapping(AppConstants.API_V1 + "/jobs")
@RequiredArgsConstructor
@Slf4j
public class JobOperationController {

    private final JobOperationService jobOperationService;
    private final DefectReportService defectReportService;
    private final ObjectMapper objectMapper;

    @Operation(summary = "List jobs (paged, filterable)")
    @GetMapping
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<Page<JobResponse>> getJobs(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<Long> ids,
            @RequestParam(required = false) List<String> statusCodes,
            @RequestParam(required = false) List<String> displayStatuses,
            @RequestParam(required = false) Long orderId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(jobOperationService.getJobs(
                code, keyword, ids, statusCodes, displayStatuses, orderId, ProductionPageHelper.clamp(pageable)));
    }

    @Operation(summary = "Get job detail")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<JobDetailResponse> getJobDetail(@PathVariable Long id) {
        return ApiResponse.ok(jobOperationService.getJobDetail(id));
    }

    @Operation(summary = "Start a job")
    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<JobResponse> startJob(@PathVariable Long id) {
        return ApiResponse.ok(jobOperationService.startJob(id, currentUserId()));
    }

    @Operation(summary = "Complete a job")
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<JobResponse> completeJob(@PathVariable Long id) {
        return ApiResponse.ok(jobOperationService.completeJob(id, currentUserId()));
    }

    @Operation(summary = "Mark a job as passed by QC")
    @PostMapping("/{id}/qc-pass")
    @PreAuthorize("hasAnyRole('QC', 'ADMIN')")
    public ApiResponse<JobResponse> qcPass(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) QcJobPassRequest body) {
        return ApiResponse.ok(jobOperationService.qcPass(id, currentUserId(), body));
    }

    @Operation(summary = "Report a defect on a job",
            description = "Accepts `application/json`, or `multipart/form-data` with a JSON part `request` and optional file part `photos`.")
    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'ADMIN')")
    public ApiResponse<DefectReportResponse> reportDefectMultipart(
            @PathVariable Long id,
            @RequestPart(value = "request", required = false) String requestJson,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos,
            HttpServletRequest request) {
        ReportDefectRequest body = parseDefectRequestBody(requestJson, request);
        return ApiResponse.ok(defectReportService.reportDefect(id, body, photos, currentUserId()));
    }

    @Operation(summary = "Report a defect on a job",
            description = "Accepts `application/json`, or `multipart/form-data` with a JSON part `request` and optional file part `photos`.")
    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'ADMIN')")
    public ApiResponse<DefectReportResponse> reportDefectJson(
            @PathVariable Long id,
            @Valid @RequestBody ReportDefectRequest body) {
        return ApiResponse.ok(defectReportService.reportDefect(id, body, null, currentUserId()));
    }

    @Operation(summary = "Start several jobs at once")
    @PostMapping("/batch-start")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<List<JobResponse>> batchStart(@RequestBody BatchStartRequest request) {
        return ApiResponse.ok(jobOperationService.batchStart(request, currentUserId()));
    }

    @Operation(summary = "Complete several jobs at once")
    @PostMapping("/batch-complete")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<List<JobResponse>> batchComplete(@RequestBody(required = false) BatchCompleteRequest request) {
        return ApiResponse.ok(jobOperationService.batchComplete(request, currentUserId()));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    private ReportDefectRequest parseDefectRequestBody(String requestJson, HttpServletRequest request) {
        try {
            if (requestJson != null && !requestJson.isBlank()) {
                return objectMapper.readValue(requestJson, ReportDefectRequest.class);
            }
            if (request instanceof MultipartHttpServletRequest multipartRequest) {
                var filePart = multipartRequest.getFile("request");
                if (filePart != null) {
                    return objectMapper.readValue(filePart.getInputStream(), ReportDefectRequest.class);
                }
                String param = multipartRequest.getParameter("request");
                if (param != null && !param.isBlank()) {
                    return objectMapper.readValue(param, ReportDefectRequest.class);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse request part JSON: {}", e.getMessage());
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Invalid defect report payload");
        }
        return new ReportDefectRequest();
    }
}
