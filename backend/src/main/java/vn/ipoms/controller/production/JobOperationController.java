package vn.ipoms.controller.production;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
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
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobLinkResponse;
import vn.ipoms.dto.response.production.JobOwnerResponse;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.QcInspectionService;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping(AppConstants.API_V1 + "/jobs")
@RequiredArgsConstructor
@Transactional
@Slf4j
public class JobOperationController {

    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final WorkerStationService workerStationService;
    private final QcInspectionService qcInspectionService;
    private final OrderStateMachineService orderStateMachineService;
    private final EmployeeRepository employeeRepository;
    private final DefectReportService defectReportService;
    private final DefectReportRepository defectReportRepository;
    private final LabDispositionRepository labDispositionRepository;
    private final ObjectMapper objectMapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<Page<JobResponse>> getJobs(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String ids,
            @RequestParam(required = false) String statusCodes,
            @RequestParam(required = false) String displayStatuses,
            @RequestParam(required = false) Long orderId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {

        List<ProductionJob> allJobs = productionJobRepository.findAll();
        if (code != null && !code.isBlank()) {
            // A remake keeps the JOB number (GBR-LL-18): scanning must resolve to the
            //
            // active attempt, not an old stopped one.
            allJobs = allJobs.stream()
                    .filter(job -> code.equalsIgnoreCase(job.getJobNo()))
                    .sorted(java.util.Comparator.comparing(ProductionJob::isJobActive).reversed()
                            .thenComparing(ProductionJob::getAttemptNo, java.util.Comparator.reverseOrder()))
                    .limit(1)
                    .toList();
        } else {
            //
            //
            // Deduplicate by jobNo so old inactive attempts don't clutter the job list with
            // duplicate entries
            Map<String, ProductionJob> latestByJobNo = new java.util.LinkedHashMap<>();
            allJobs.stream()
                    .sorted(java.util.Comparator.comparing(ProductionJob::isJobActive)
                            .thenComparing(ProductionJob::getAttemptNo))
                    .forEach(j -> {
                        if (j.getJobNo() != null) {
                            latestByJobNo.put(j.getJobNo(), j);
                        }
                    });
            allJobs = new ArrayList<>(latestByJobNo.values());
        }
        List<JobResponse> filtered = allJobs.stream()
                .filter(job -> {
                    if (code != null && !code.isBlank()) {
                        return true;
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        String pattern = keyword.toLowerCase();
                        boolean matchJobNo = job.getJobNo() != null && job.getJobNo().toLowerCase().contains(pattern);
                        boolean matchOrder = job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null &&
                                job.getOrderItem().getRxOrder().getOrderCode() != null &&
                                job.getOrderItem().getRxOrder().getOrderCode().toLowerCase().contains(pattern);
                        if (!matchJobNo && !matchOrder)
                            return false;
                    }
                    if (ids != null && !ids.isBlank()) {
                        List<Long> idList = Arrays.stream(ids.split(","))
                                .map(String::trim)
                                .map(Long::parseLong)
                                .toList();
                        List<Long> resolvedIds = new ArrayList<>();
                        for (Long jId : idList) {
                            ProductionJob pj = productionJobRepository.findById(jId).orElse(null);
                            if (pj != null && !pj.isJobActive() && pj.getOrderItem() != null) {
                                ProductionJob activeAttempt = productionJobRepository
                                        .findByOrderItemIdOrderByAttemptNoAsc(pj.getOrderItem().getId())
                                        .stream()
                                        .filter(ProductionJob::isJobActive)
                                        .findFirst()
                                        .orElse(pj);
                                resolvedIds.add(activeAttempt.getId());
                            } else {
                                resolvedIds.add(jId);
                            }
                        }
                        if (!resolvedIds.contains(job.getId()))
                            return false;
                    }
                    if (orderId != null) {
                        if (job.getOrderItem() == null || job.getOrderItem().getRxOrder() == null ||
                                !Objects.equals(job.getOrderItem().getRxOrder().getId(), orderId)) {
                            return false;
                        }
                    }
                    return true;
                })
                .map(this::mapToJobResponse)

                .filter(jobResp -> {
                    String effectiveStatuses = (displayStatuses != null && !displayStatuses.isBlank()) ? displayStatuses
                            : statusCodes;
                    if (effectiveStatuses != null && !effectiveStatuses.isBlank()) {
                        List<String> statuses = Arrays.stream(effectiveStatuses.split(","))
                                .map(String::trim)
                                .toList();
                        return statuses.contains(jobResp.getStatus());
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<JobResponse> pageContent = start <= end ? filtered.subList(start, end) : List.of();
        return ApiResponse.ok(new PageImpl<>(pageContent, pageable, filtered.size()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<JobDetailResponse> getJobDetail(@PathVariable Long id) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return ApiResponse.ok(mapToJobDetailResponse(job));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<JobResponse> startJob(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        Employee worker = employeeRepository.findByUserId(userId)
                .orElseGet(() -> employeeRepository.findById(userId).orElse(null));
        Long employeeId = worker != null ? worker.getId() : 1L;

        workerStationService.startJob(id, employeeId);

        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return ApiResponse.ok(mapToJobResponse(updated));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<JobResponse> completeJob(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        Employee worker = employeeRepository.findByUserId(userId)
                .orElseGet(() -> employeeRepository.findById(userId).orElse(null));
        Long employeeId = worker != null ? worker.getId() : 1L;

        workerStationService.completeJob(id, employeeId);

        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return ApiResponse.ok(mapToJobResponse(updated));
    }

    @PostMapping("/{id}/qc-pass")
    @PreAuthorize("hasAnyRole('QC', 'ADMIN')")
    public ApiResponse<JobResponse> qcPass(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        Employee inspector = employeeRepository.findByUserId(userId)
                .orElseGet(() -> employeeRepository.findById(userId).orElse(null));
        Long employeeId = inspector != null ? inspector.getId() : 1L;

        ProductionJob updated = qcInspectionService.passJobQc(id, employeeId, body);
        return ApiResponse.ok(mapToJobResponse(updated));
    }

    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'ADMIN')")
    public ApiResponse<DefectReportResponse> reportDefectMultipart(
            @PathVariable Long id,
            @RequestPart(value = "request", required = false) String requestJson,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos,
            HttpServletRequest request) {
        Map<String, Object> body = parseDefectRequestBody(requestJson, request);
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        return ApiResponse.ok(defectReportService.reportDefect(id, body, photos, userId));
    }

    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('WORKER', 'QC', 'ADMIN')")
    public ApiResponse<DefectReportResponse> reportDefectJson(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        return ApiResponse.ok(defectReportService.reportDefect(id, body, null, userId));
    }

    private Map<String, Object> parseDefectRequestBody(String requestJson, HttpServletRequest request) {
        Map<String, Object> body = new java.util.HashMap<>();
        try {
            if (requestJson != null && !requestJson.isBlank()) {
                body = objectMapper.readValue(requestJson, new TypeReference<Map<String, Object>>() {});
            } else if (request instanceof MultipartHttpServletRequest multipartRequest) {
                var filePart = multipartRequest.getFile("request");
                if (filePart != null) {
                    body = objectMapper.readValue(filePart.getInputStream(), new TypeReference<Map<String, Object>>() {});
                } else {
                    String param = multipartRequest.getParameter("request");
                    if (param != null && !param.isBlank()) {
                        body = objectMapper.readValue(param, new TypeReference<Map<String, Object>>() {});
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse request part JSON: {}", e.getMessage());
        }
        return body;
    }

    @PostMapping("/batch-start")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<List<JobResponse>> batchStart(@RequestBody BatchStartRequest request) {
        List<JobResponse> responses = new ArrayList<>();
        if (request.getJobIds() != null) {
            for (Long id : request.getJobIds()) {
                responses.add(startJob(id).getData());
            }
        }
        return ApiResponse.ok(responses);
    }

    @PostMapping("/batch-complete")
    @PreAuthorize("hasAnyRole('WORKER', 'ADMIN')")
    public ApiResponse<List<JobResponse>> batchComplete(@RequestBody(required = false) BatchCompleteRequest request) {
        List<JobResponse> responses = new ArrayList<>();
        if (request != null && request.getJobIds() != null && !request.getJobIds().isEmpty()) {
            for (Long jobId : request.getJobIds()) {
                responses.add(completeJob(jobId).getData());
            }
        } else if (request != null && request.getItems() != null) {
            for (BatchCompleteRequest.BatchCompleteItemRequest item : request.getItems()) {
                if (item.getJobId() != null) {
                    responses.add(completeJob(item.getJobId()).getData());
                }
            }
        }
        return ApiResponse.ok(responses);
    }

    private JobResponse mapToJobResponse(ProductionJob job) {
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .orElseGet(() -> {
                    if (job.getStatus() == ProductionJobStatus.STOPPED) {
                        return executions.stream()
                                .filter(e -> e.getStatus() == StageExecutionStatus.STOPPED)
                                .findFirst()
                                .orElse(null);
                    }
                    return null;
                });
        if (current == null) {
            current = executions.stream()
                    .filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED)
                    .findFirst()
                    .orElse(executions.isEmpty() ? null : executions.get(executions.size() - 1));
        }

        List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean hasWaitingQc1 = jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC1);
        boolean hasWaitingQc2 = jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC2);
        boolean hasConfirmedFail = jobLenses.stream()
                .anyMatch(l -> l.getLensStatus() == LensStatus.FAIL_1 || l.getLensStatus() == LensStatus.FAIL_2);
        boolean hasCancelled = jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.CANCELLED);
        boolean hasRemade = jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.REMADE);

        List<DefectReport> defectReports = defectReportRepository
                .findByProductionJobIdOrderByReportedAtDesc(job.getId());
        boolean hasOpenDefect = defectReports.stream()
                .anyMatch(dr -> labDispositionRepository.findByDefectReportId(dr.getId()).isEmpty());
        boolean hasWaitingQcConfirmation = defectReports.stream()
                .anyMatch(dr -> dr.getSource() == DefectSource.WORKER && dr.getQcInspection() == null
                        && !"DISMISSED".equalsIgnoreCase(dr.getQcRecommendation())
                        && labDispositionRepository.findByDefectReportId(dr.getId()).isEmpty());
        boolean hasAwaitingLabDecision = defectReports.stream()
                .anyMatch(dr -> (dr.getSource() == DefectSource.QC || dr.getQcInspection() != null)
                        && !"DISMISSED".equalsIgnoreCase(dr.getQcRecommendation())
                        && labDispositionRepository.findByDefectReportId(dr.getId()).isEmpty());

        String stageName = (current != null && current.getStage() != null && current.getStage().getName() != null)
                ? current.getStage().getName().trim()
                : "";
        String stageCode = "PREPARATION";
        if ("Surface".equalsIgnoreCase(stageName)) {
            stageCode = "SURFACE";
        } else if ("Hard Coat".equalsIgnoreCase(stageName)) {
            stageCode = "HARD_COAT";
        } else if ("AR Coat".equalsIgnoreCase(stageName)) {
            stageCode = "AR_COAT";
        } else if ("Printing & Packing".equalsIgnoreCase(stageName)
                || "Printing and Packing".equalsIgnoreCase(stageName)) {
            stageCode = "PRINTING_PACKING";
        } else if ("Printing".equalsIgnoreCase(stageName)) {
            stageCode = "PRINTING";
        } else if ("Packing".equalsIgnoreCase(stageName)) {
            stageCode = "PACKING";
        } else if ("QC1".equalsIgnoreCase(stageName)) {
            stageCode = "QC1";
        } else if ("QC2".equalsIgnoreCase(stageName)) {
            stageCode = "QC2";
        } else if (current != null && current.getStage() != null) {
            stageCode = switch (current.getStage().getStageNo()) {
                case 1 -> "PREPARATION";
                case 2 -> "SURFACE";
                case 3 -> "HARD_COAT";
                case 4 -> "AR_COAT";
                case 5 -> "PRINTING_PACKING";
                default -> stageName.toUpperCase().replace(" ", "_");
            };
        }

        JobStageResponse stageResp = current != null && current.getStage() != null ? JobStageResponse.builder()
                .id(current.getStage().getId())
                .stageCode(stageCode)
                .stageName(current.getStage().getName())
                .seqNo(current.getSeq())
                .build() : null;

        String qcGate = null;
        if (hasWaitingQc1) {
            qcGate = "QC1";
        } else if (hasWaitingQc2) {
            qcGate = "QC2";
        } else if (current != null && current.getStage() != null) {
            if ("QC1".equalsIgnoreCase(current.getStage().getName()))
                qcGate = "QC1";
            else if ("QC2".equalsIgnoreCase(current.getStage().getName()))
                qcGate = "QC2";
        }

        String status;
        if (job.getStatus() == ProductionJobStatus.COMPLETED) {
            status = "FINISHED";
        } else if (hasWaitingQcConfirmation) {
            status = "STOPPED";
        } else if (hasAwaitingLabDecision || hasConfirmedFail) {
            status = "FAIL";
        } else if (job.getStatus() == ProductionJobStatus.STOPPED) {
            status = "STOPPED";
        } else if (hasWaitingQc1 || hasWaitingQc2) {
            status = "WAITING_QC";
        } else if (hasCancelled) {
            status = "CANCELLED";
        } else if (hasRemade) {
            status = "REPLACED";
        } else if (current != null && current.getStage() != null &&
                ("QC1".equalsIgnoreCase(current.getStage().getName())
                        || "QC2".equalsIgnoreCase(current.getStage().getName()))
                &&
                current.getStatus() != StageExecutionStatus.FINISHED) {
            status = "WAITING_QC";
        } else if (current != null) {
            if (current.getStatus() == StageExecutionStatus.FINISHED) {
                status = "FINISHED";
            } else if (current.getStatus() == StageExecutionStatus.IN_PROCESS) {
                status = "IN_PROGRESS";
            } else if (current.getStatus() == StageExecutionStatus.STOPPED) {
                status = "STOPPED";
            } else {
                status = "NOT_STARTED";
            }
        } else {
            status = "NOT_STARTED";
        }

        JobOwnerResponse owner = current != null && current.getWorker() != null ? JobOwnerResponse.builder()
                .employeeId(current.getWorker().getId())
                .name(current.getWorker().getFullName())
                .build() : null;

        List<String> eyes = job.getOrderItem() != null && job.getOrderItem().getEyes() != null ? job.getOrderItem()
                .getEyes().stream().map(e -> e.getSide() != null ? e.getSide().name() : "L").toList()
                : List.of("R", "L");

        String lensName = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null
                ? job.getOrderItem().getLensProduct().getNameDaisy()
                : "Standard RX Lens";

        String jobStatusStr = job.getStatus() != null ? job.getStatus().name() : "ACTIVE";
        String stageStatusStr = current != null && current.getStatus() != null ? current.getStatus().name()
                : "NOT_STARTED";
        String lensStatusStr = !jobLenses.isEmpty() && jobLenses.get(0).getLensStatus() != null
                ? jobLenses.get(0).getLensStatus().name()
                : (current != null && current.getStatus() == StageExecutionStatus.FINISHED ? "READY_TO_DELIVERY"
                        : "IN_PRODUCTION");

        return JobResponse.builder()
                .id(job.getId())
                .jobNumber(job.getJobNo())
                .orderId(job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null
                        ? job.getOrderItem().getRxOrder().getId()
                        : null)
                .orderCode(job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null
                        ? job.getOrderItem().getRxOrder().getOrderCode()
                        : null)
                .orderStatus(job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null
                        && job.getOrderItem().getRxOrder().getOrderStatus() != null
                                ? job.getOrderItem().getRxOrder().getOrderStatus().getCode()
                                : "IN_PROCESS")
                .itemId(job.getOrderItem() != null ? job.getOrderItem().getId() : null)
                .lensName(lensName)
                .eyes(eyes)
                .lensCount(eyes.size())
                .stage(stageResp)
                .step(null)
                .status(status)
                .jobStatus(jobStatusStr)
                .stageStatus(stageStatusStr)
                .lensStatus(lensStatusStr)
                .qcGate(qcGate)
                .owner(owner)
                .startedAt(current != null ? current.getStartedAt() : null)
                .finishedAt(current != null ? current.getCompletedAt() : null)
                .arCoated(executions.stream()
                        .anyMatch(e -> e.getStage() != null
                                && ("AR Coat".equalsIgnoreCase(e.getStage().getName())
                                        || e.getStage().getStageNo() == 4)
                                && e.getStatus() == StageExecutionStatus.FINISHED))
                .hasPendingChangeRequest(false)
                .hasOpenDefect(hasOpenDefect)
                .build();
    }

    private JobDetailResponse mapToJobDetailResponse(ProductionJob job) {
        JobResponse base = mapToJobResponse(job);
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());

        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (job.getOrderItem() != null && job.getOrderItem().getEyes() != null) {
            for (OrderEye eye : job.getOrderItem().getEyes()) {
                prescription.add(JobPrescriptionEyeResponse.builder()
                        .eye(eye.getSide() != null ? eye.getSide().name() : "L")
                        .sph(eye.getSph() != null ? eye.getSph().doubleValue() : 0.0)
                        .cyl(eye.getCyl() != null ? eye.getCyl().doubleValue() : 0.0)
                        .axis(eye.getAxis() != null ? eye.getAxis().doubleValue() : null)
                        .add(eye.getAddPower() != null ? eye.getAddPower().doubleValue() : null)
                        .quantity(1)
                        .build());
            }
        }

        String coatingName = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null
                        ? job.getOrderItem().getLensProduct().getCoating().getName()
                        : null;

        boolean skipAr = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getCoating() != null &&
                !job.getOrderItem().getLensProduct().getCoating().isHasArCoat();

        String refIndex = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null &&
                job.getOrderItem().getLensProduct().getRefractiveIndex() != null &&
                job.getOrderItem().getLensProduct().getRefractiveIndex().getIndexValue() != null
                        ? job.getOrderItem().getLensProduct().getRefractiveIndex().getIndexValue().toString()
                        : "1.56";

        List<Long> routeStageIds = executions.stream()
                .filter(e -> e.getStage() != null)
                .map(e -> e.getStage().getId())
                .toList();

        return JobDetailResponse.builder()
                .id(base.getId())
                .jobNumber(base.getJobNumber())
                .orderId(base.getOrderId())
                .orderCode(base.getOrderCode())
                .orderStatus(base.getOrderStatus())
                .itemId(base.getItemId())
                .lensName(base.getLensName())
                .eyes(base.getEyes())
                .lensCount(base.getLensCount())
                .stage(base.getStage())
                .step(base.getStep())
                .status(base.getStatus())
                .jobStatus(base.getJobStatus())
                .stageStatus(base.getStageStatus())
                .lensStatus(base.getLensStatus())
                .qcGate(base.getQcGate())
                .owner(base.getOwner())
                .startedAt(base.getStartedAt())
                .finishedAt(base.getFinishedAt())
                .arCoated(base.isArCoated())
                .hasPendingChangeRequest(base.isHasPendingChangeRequest())
                .hasOpenDefect(base.isHasOpenDefect())
                .coatingName(coatingName)
                .skipArCoat(skipAr)
                .hasArCoat(!skipAr)
                .refractiveIndex(refIndex)
                .prescription(prescription)
                .blankCode(null)
                .routeStageIds(routeStageIds)
                .orderStageIds(routeStageIds)
                .replacesJob(null)
                .replacedBy(null)
                .reworkCount(job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .build();
    }
}