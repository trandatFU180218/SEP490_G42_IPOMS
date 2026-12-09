package vn.ipoms.controller.quality;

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
import vn.ipoms.dto.request.quality.QcFailRequest;
import vn.ipoms.dto.request.quality.QcPassRequest;
import vn.ipoms.dto.request.quality.WorkerDefectRequest;
import vn.ipoms.dto.response.production.StationLensDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.dto.response.quality.QcInspectionResponse;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.service.quality.QcInspectionService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/qc")
@RequiredArgsConstructor
public class QcInspectionController {

    private final QcInspectionService qcInspectionService;

    @PostMapping("/inspections/pass")
    @PreAuthorize("hasAnyRole('QC', 'ADMIN')")
    public ApiResponse<QcInspectionResponse> submitPass(@Valid @RequestBody QcPassRequest request) {
        QcInspection qc = qcInspectionService.submitQcPass(
                request.getJobLensId(),
                request.getCheckpoint(),
                request.getSph(),
                request.getCyl(),
                request.getAxis(),
                request.getRemarks(),
                request.getQcEmployeeId()
        );
        return ApiResponse.ok(QcInspectionResponse.from(qc));
    }

    @PostMapping("/inspections/fail")
    @PreAuthorize("hasAnyRole('QC', 'ADMIN')")
    public ApiResponse<DefectReportResponse> submitFail(@Valid @RequestBody QcFailRequest request) {
        DefectReport report = qcInspectionService.submitQcFail(
                request.getJobLensId(),
                request.getCheckpoint(),
                request.getSph(),
                request.getCyl(),
                request.getAxis(),
                request.getDefectCodeId(),
                request.getResponsibleStageId(),
                request.getResponsibleWorkerId(),
                request.getDescription(),
                request.getQcEmployeeId()
        );
        return ApiResponse.ok(DefectReportResponse.from(report));
    }

    @PostMapping("/worker-defects")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<DefectReportResponse> submitWorkerDefect(@Valid @RequestBody WorkerDefectRequest request) {
        DefectReport report = qcInspectionService.submitWorkerDefectReport(
                request.getJobLensId(),
                request.getDefectCodeId(),
                request.getResponsibleStageId(),
                request.getDescription(),
                request.getWorkerEmployeeId()
        );
        return ApiResponse.ok(DefectReportResponse.from(report));
    }

    @GetMapping("/defect-reports/{id}")
    @PreAuthorize("hasAnyRole('QC', 'WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<DefectReportResponse> getDefectReport(@PathVariable Long id) {
        DefectReport report = qcInspectionService.getDefectReportDetail(id);
        return ApiResponse.ok(DefectReportResponse.from(report));
    }

    @GetMapping("/defect-reports")
    @PreAuthorize("hasAnyRole('QC', 'WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<Page<DefectReportResponse>> getDefectReports(
            @RequestParam(required = false) DefectSource source,
            @RequestParam(required = false) Long stageId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<DefectReport> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (source != null) {
                predicates.add(cb.equal(root.get("source"), source));
            }
            if (stageId != null) {
                predicates.add(cb.equal(root.get("responsibleStage").get("id"), stageId));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Page<DefectReportResponse> page = qcInspectionService.getDefectReports(spec, pageable)
                .map(DefectReportResponse::from);
        return ApiResponse.ok(page);
    }

    @GetMapping("/defect-groups")
    @PreAuthorize("hasAnyRole('QC', 'WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<DefectGroup>> listDefectGroups() {
        return ApiResponse.ok(qcInspectionService.listDefectGroups());
    }

    @GetMapping("/defect-codes")
    @PreAuthorize("hasAnyRole('QC', 'WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<DefectCode>> listDefectCodes(@RequestParam Long groupId) {
        return ApiResponse.ok(qcInspectionService.listDefectCodesByGroup(groupId));
    }

    @GetMapping("/lens/{jobLensId}")
    @PreAuthorize("hasAnyRole('QC', 'WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<StationLensDetailResponse> getLensPrescription(@PathVariable Long jobLensId) {
        JobLens lens = qcInspectionService.getLensInspectionDetail(jobLensId);
        return ApiResponse.ok(StationLensDetailResponse.from(lens));
    }
}
