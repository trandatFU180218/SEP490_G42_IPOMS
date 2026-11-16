package vn.ipoms.controller.quality;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.quality.DispositionRequest;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.quality.LabDispositionService;
import vn.ipoms.service.quality.QcInspectionService;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping(AppConstants.API_V1 + "/defect-reports")
@RequiredArgsConstructor
public class DefectReportOperationController {

    private final DefectReportRepository defectReportRepository;
    private final LabDispositionRepository labDispositionRepository;
    private final LabDispositionService labDispositionService;
    private final QcInspectionService qcInspectionService;
    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;

    @GetMapping
    public ApiResponse<Page<DefectReportDetailResponse>> getDefectReports(
            @RequestParam(required = false) String statusCodes,
            @RequestParam(required = false) String decision,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long jobId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {

        List<DefectReport> all = defectReportRepository.findAll();
        List<DefectReportDetailResponse> mapped = all.stream()
                .filter(report -> {
                    if (jobId != null) {
                        Long rJobId = report.getJobLens() != null && report.getJobLens().getProductionJob() != null
                                ? report.getJobLens().getProductionJob().getId() : null;
                        if (!jobId.equals(rJobId)) return false;
                    }
                    return true;
                })
                .map(this::mapToDetailResponse)
                .filter(resp -> {
                    if (statusCodes != null && !statusCodes.isBlank()) {
                        List<String> statuses = Arrays.stream(statusCodes.split(","))
                                .map(String::trim)
                                .toList();
                        if (!statuses.contains(resp.getStatus())) return false;
                    }
                    if (decision != null && !decision.isBlank() && !"ALL".equalsIgnoreCase(decision)) {
                        String decVal = resp.getDecision() != null ? resp.getDecision().getDecision() : null;
                        if (decVal == null) return false;
                        boolean match = decision.equalsIgnoreCase(decVal)
                                || ("REMAKE".equalsIgnoreCase(decision) && "NEW_BLANK".equalsIgnoreCase(decVal))
                                || ("NEW_BLANK".equalsIgnoreCase(decision) && "REMAKE".equalsIgnoreCase(decVal))
                                || ("REWORK".equalsIgnoreCase(decision) && "SAME_LENS".equalsIgnoreCase(decVal))
                                || ("SAME_LENS".equalsIgnoreCase(decision) && "REWORK".equalsIgnoreCase(decVal))
                                || ("REJECTED".equalsIgnoreCase(decision) && "REJECT_ITEM".equalsIgnoreCase(decVal))
                                || ("REJECT_ITEM".equalsIgnoreCase(decision) && "REJECTED".equalsIgnoreCase(decVal));
                        if (!match) return false;
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String pattern = keyword.toLowerCase();
                        boolean matchJob = resp.getJobNumber() != null && resp.getJobNumber().toLowerCase().contains(pattern);
                        boolean matchOrder = resp.getOrderCode() != null && resp.getOrderCode().toLowerCase().contains(pattern);
                        boolean matchDefect = resp.getDefectCode() != null && (
                                (resp.getDefectCode().getCode() != null && resp.getDefectCode().getCode().toLowerCase().contains(pattern)) ||
                                        (resp.getDefectCode().getName() != null && resp.getDefectCode().getName().toLowerCase().contains(pattern)));
                        if (!matchJob && !matchOrder && !matchDefect) return false;
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), mapped.size());
        List<DefectReportDetailResponse> content = start <= end ? mapped.subList(start, end) : List.of();
        return ApiResponse.ok(new PageImpl<>(content, pageable, mapped.size()));
    }

    @GetMapping("/{id}")
    public ApiResponse<DefectReportDetailResponse> getDefectReportDetail(@PathVariable Long id) {
        DefectReport report = defectReportRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return ApiResponse.ok(mapToDetailResponse(report));
    }

    @PostMapping("/{id}/disposition")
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
            Long returnStageId = request.getReworkStageId() != null ? request.getReworkStageId() : 1L;
            labDispositionService.executeRework(id, returnStageId, request.getReason(), userId);
        } else {
            labDispositionService.executeReject(id, request.getReason(), userId);
        }

        DefectReport updated = defectReportRepository.findById(id).orElseThrow();
        return ApiResponse.ok(mapToDetailResponse(updated));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<DefectReportDetailResponse> confirmDefect(
            @PathVariable Long id,
            @RequestBody(required = false) Object body) {
        DefectReport report = defectReportRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        if (report.getJobLens() != null) {
            report.getJobLens().setLensStatus(LensStatus.WAITING_DISPOSITION);
        }
        return ApiResponse.ok(mapToDetailResponse(report));
    }

    @PostMapping("/{id}/dismiss")
    public ApiResponse<DefectReportDetailResponse> dismissDefect(
            @PathVariable Long id,
            @RequestBody(required = false) Object body) {
        DefectReport report = defectReportRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        if (report.getJobLens() != null) {
            report.getJobLens().setLensStatus(LensStatus.IN_PRODUCTION);
        }
        return ApiResponse.ok(mapToDetailResponse(report));
    }

    private DefectReportDetailResponse mapToDetailResponse(DefectReport report) {
        Optional<LabDisposition> dispOpt = labDispositionRepository.findByDefectReportId(report.getId());
        String status;
        if (dispOpt.isPresent()) {
            status = "DECIDED";
        } else if (report.getSource() == DefectSource.WORKER) {
            status = "WAITING_QC_CONFIRMATION";
        } else {
            status = "AWAITING_LAB_DECISION";
        }

        JobLens lens = report.getJobLens();
        ProductionJob job = lens != null ? lens.getProductionJob() : null;

        String eye = (report.getEye() != null && !report.getEye().isBlank())
                ? report.getEye()
                : ((lens != null && lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                        ? lens.getOrderEye().getSide().name() : "L");

        DefectReportDetailResponse.NamedItem defectCode = report.getDefectCode() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getDefectCode().getId())
                        .code(report.getDefectCode().getCode())
                        .name(report.getDefectCode().getName())
                        .build() : null;

        DefectReportDetailResponse.NamedItem originStage = report.getResponsibleStage() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getResponsibleStage().getId())
                        .code(report.getResponsibleStage().getStageCode())
                        .name(report.getResponsibleStage().getName())
                        .stageCode(report.getResponsibleStage().getStageCode())
                        .stageName(report.getResponsibleStage().getName())
                        .build() : null;

        DefectReportDetailResponse.NamedItem responsible = report.getResponsibleWorker() != null ?
                DefectReportDetailResponse.NamedItem.builder()
                        .id(report.getResponsibleWorker().getId())
                        .code(report.getResponsibleWorker().getEmployeeCode() != null
                                ? report.getResponsibleWorker().getEmployeeCode()
                                : "EMP" + report.getResponsibleWorker().getId())
                        .employeeId(report.getResponsibleWorker().getId())
                        .name(report.getResponsibleWorker().getFullName())
                        .build() : null;

        DefectReportDetailResponse.DecisionInfo decisionInfo = dispOpt.map(disp -> {
            String decisionCode = disp.getDecision() != null ? disp.getDecision().name() : null;
            DefectReportDetailResponse.NamedItem reworkStage = disp.getReturnStage() != null ?
                    DefectReportDetailResponse.NamedItem.builder()
                            .id(disp.getReturnStage().getId())
                            .code(disp.getReturnStage().getStageCode())
                            .name(disp.getReturnStage().getName())
                            .stageCode(disp.getReturnStage().getStageCode())
                            .stageName(disp.getReturnStage().getName())
                            .build() : null;
            String newJobNo = disp.getRemakeJob() != null ? disp.getRemakeJob().getJobNo() : null;
            String decidedByName = disp.getDecidedBy() != null ? disp.getDecidedBy().getUsername() : "Lab Leader";
            return DefectReportDetailResponse.DecisionInfo.builder()
                    .decision(decisionCode)
                    .reworkStage(reworkStage)
                    .newJobNumber(newJobNo)
                    .reason(disp.getReason())
                    .decidedBy(decidedByName)
                    .decidedAt(disp.getDecidedAt())
                    .build();
        }).orElse(null);

        Long orderId = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null)
                ? job.getOrderItem().getRxOrder().getId() : null;
        String orderCode = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null)
                ? job.getOrderItem().getRxOrder().getOrderCode() : null;
        String priority = (job != null && job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null &&
                job.getOrderItem().getRxOrder().isUrgent())
                ? "URGENT" : "NORMAL";
        Long itemId = (job != null && job.getOrderItem() != null) ? job.getOrderItem().getId() : null;
        Long lensId = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null)
                ? job.getOrderItem().getLensProduct().getId() : null;
        String lensName = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null)
                ? job.getOrderItem().getLensProduct().getNameDaisy() : "Standard Lens";

        String coatingName = (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null)
                ? job.getOrderItem().getLensProduct().getCoating().getName() : null;

        boolean skipArCoat = false;
        if (job != null && job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null) {
            skipArCoat = !job.getOrderItem().getLensProduct().getCoating().isHasArCoat();
        }

        String checkpoint = (report.getQcInspection() != null && report.getQcInspection().getCheckpoint() != null)
                ? report.getQcInspection().getCheckpoint().name() : "QC1";

        String reportedByName = report.getReportedBy() != null ? report.getReportedBy().getFullName() : "Worker";

        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (job != null && job.getOrderItem() != null && job.getOrderItem().getEyes() != null) {
            for (OrderEye eyeItem : job.getOrderItem().getEyes()) {
                prescription.add(JobPrescriptionEyeResponse.builder()
                        .eye(eyeItem.getSide() != null ? eyeItem.getSide().name() : "L")
                        .sph(eyeItem.getSph() != null ? eyeItem.getSph().doubleValue() : 0.0)
                        .cyl(eyeItem.getCyl() != null ? eyeItem.getCyl().doubleValue() : 0.0)
                        .axis(eyeItem.getAxis() != null ? eyeItem.getAxis().doubleValue() : null)
                        .add(eyeItem.getAddPower() != null ? eyeItem.getAddPower().doubleValue() : null)
                        .quantity(1)
                        .build());
            }
        }

        List<Long> routeStageIds = new ArrayList<>();
        boolean arCoated = false;
        JobStageResponse currentJobStage = null;
        if (job != null) {
            List<StageExecution> execs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
            for (StageExecution exec : execs) {
                if (exec.getStage() != null) {
                    routeStageIds.add(exec.getStage().getId());
                }
            }
            arCoated = execs.stream().anyMatch(e -> e.getStage() != null && e.getStage().getStageNo() == 5 && e.getStatus() == StageExecutionStatus.FINISHED);

            StageExecution currentExec = execs.stream()
                    .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS || e.getStatus() == StageExecutionStatus.STOPPED)
                    .findFirst()
                    .orElse(execs.stream().filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED).findFirst().orElse(null));
            if (currentExec != null && currentExec.getStage() != null) {
                currentJobStage = JobStageResponse.builder()
                        .id(currentExec.getStage().getId())
                        .stageCode(currentExec.getStage().getStageCode())
                        .stageName(currentExec.getStage().getName())
                        .seqNo(currentExec.getSeq())
                        .build();
            }
        }
        if (routeStageIds.isEmpty()) {
            List<ProductionStage> allStages = productionStageRepository.findAllByOrderByStageNoAsc();
            for (ProductionStage stage : allStages) {
                routeStageIds.add(stage.getId());
            }
        }
        if (currentJobStage == null) {
            currentJobStage = JobStageResponse.builder().id(2L).stageCode("SURFACE").stageName("Surface").seqNo(2).build();
        }

        String blankCode = (lens != null && lens.getBlank() != null) ? lens.getBlank().getBlankCode() : null;

        String qcRec = (report.getQcRecommendation() != null && !report.getQcRecommendation().isBlank())
                ? report.getQcRecommendation() : "REWORK";

        return DefectReportDetailResponse.builder()
                .id(report.getId())
                .status(status)
                .source(report.getSource() != null ? report.getSource().name() : "QC")
                .checkpoint(checkpoint)
                .failLevel("FAIL_1")
                .qcRecommendation(qcRec)
                .orderId(orderId)
                .orderCode(orderCode)
                .priority(priority)
                .itemId(itemId)
                .lensId(lensId)
                .lensName(lensName)
                .coatingName(coatingName)
                .skipArCoat(skipArCoat)
                .jobId(job != null ? job.getId() : null)
                .jobNumber(job != null ? job.getJobNo() : null)
                .jobStage(currentJobStage)
                .routeStageIds(routeStageIds)
                .eye(eye)
                .defectCode(defectCode)
                .originStage(originStage)
                .responsible(responsible)
                .description(report.getDescription())
                .photoCount(0)
                .reportedBy(reportedByName)
                .reportedAt(report.getReportedAt())
                .confirmedBy(null)
                .confirmedAt(null)
                .decision(decisionInfo)
                .blankCode(blankCode)
                .reworkCount(job != null && job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .arCoated(arCoated)
                .prescription(prescription)
                .build();
    }
}
