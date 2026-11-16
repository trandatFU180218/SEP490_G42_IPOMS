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
import vn.ipoms.dto.request.production.CompleteJobRequest;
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
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.service.quality.QcInspectionService;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private final DefectReportRepository defectReportRepository;
    private final ObjectMapper objectMapper;

    @GetMapping
    public ApiResponse<Page<JobResponse>> getJobs(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String ids,
            @RequestParam(required = false) String statusCodes,
            @RequestParam(required = false) Long orderId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {

        List<ProductionJob> allJobs = productionJobRepository.findAll();
        if (code != null && !code.isBlank()) {
            // A remake keeps the JOB number (GBR-LL-18): scanning must resolve to the active attempt, not an old stopped one.
            allJobs = allJobs.stream()
                    .filter(job -> code.equalsIgnoreCase(job.getJobNo()))
                    .sorted(java.util.Comparator.comparing(ProductionJob::isJobActive).reversed()
                            .thenComparing(ProductionJob::getAttemptNo, java.util.Comparator.reverseOrder()))
                    .limit(1)
                    .toList();
        } else {
            // Deduplicate by jobNo so old inactive attempts don't clutter the job list with duplicate entries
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
                    if (statusCodes != null && !statusCodes.isBlank()) {
                        List<String> statuses = Arrays.stream(statusCodes.split(","))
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
    public ApiResponse<JobDetailResponse> getJobDetail(@PathVariable Long id) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return ApiResponse.ok(mapToJobDetailResponse(job));
    }

    @PostMapping("/{id}/start")
    public ApiResponse<JobResponse> startJob(@PathVariable Long id) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(id);
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "No pending stage to start"));

        Long employeeId = SecurityUtils.getCurrentUserId().orElse(1L);
        workerStationService.scanStartStage(current.getId(), employeeId);

        ProductionJob updated = productionJobRepository.findById(id).orElse(job);
        return ApiResponse.ok(mapToJobResponse(updated));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<JobResponse> completeJob(
            @PathVariable Long id,
            @RequestBody(required = false) CompleteJobRequest request) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(id);
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "No stage currently in progress"));

        Long employeeId = SecurityUtils.getCurrentUserId().orElse(1L);
        workerStationService.scanFinishStage(current.getId(), employeeId);

        ProductionJob updated = productionJobRepository.findById(id).orElse(job);
        return ApiResponse.ok(mapToJobResponse(updated));
    }

    @PostMapping("/{id}/qc-pass")
    public ApiResponse<JobResponse> qcPass(@PathVariable Long id) {
        try {
            ProductionJob job = productionJobRepository.findById(id)
                    .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
            List<JobLens> lenses = jobLensRepository.findByProductionJobId(id);
            JobLens lens = lenses.isEmpty() ? null : lenses.get(0);
            if (lens != null) {
                List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(id);
                StageExecution current = executions.stream()
                        .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS
                                || e.getStatus() == StageExecutionStatus.NOT_STARTED)
                        .findFirst()
                        .orElse(null);
                QcCheckpoint cp = (current != null && current.getStage() != null && current.getStage().getStageNo() == 7)
                        ? QcCheckpoint.QC2
                        : QcCheckpoint.QC1;

                Long employeeId = SecurityUtils.getCurrentUserId().orElse(1L);
                for (JobLens l : lenses) {
                    qcInspectionService.submitQcPass(l.getId(), cp, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 0,
                            "QC Passed", employeeId);
                }

                if (current != null) {
                    Employee inspector = employeeRepository.findById(employeeId).orElse(null);
                    if (current.getWorker() == null && inspector != null) {
                        current.setWorker(inspector);
                    }
                    if (current.getStartedAt() == null) {
                        current.setStartedAt(java.time.LocalDateTime.now());
                    }
                    current.setStatus(StageExecutionStatus.FINISHED);
                    current.setCompletedAt(java.time.LocalDateTime.now());
                    stageExecutionRepository.save(current);

                    // If this is the last stage of the job, complete job & set order READY_TO_DELIVERY
                    boolean hasNextStage = executions.stream()
                            .anyMatch(e -> e.getSeq() > current.getSeq());
                    if (!hasNextStage) {
                        job.setStatus(ProductionJobStatus.COMPLETED);
                        productionJobRepository.save(job);
                        for (JobLens l : lenses) {
                            l.setLensStatus(LensStatus.READY_TO_DELIVERY);
                            jobLensRepository.save(l);
                        }
                        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
                            orderStateMachineService.transition(job.getOrderItem().getRxOrder().getId(),
                                    OrderStatusCode.READY_TO_DELIVERY, "Completed " + (current.getStage() != null ? current.getStage().getName() : "QC2"), null);
                        }
                    }
                }
            }

            ProductionJob updated = productionJobRepository.findById(id).orElse(job);
            return ApiResponse.ok(mapToJobResponse(updated));
        } catch (AppException ae) {
            throw ae;
        } catch (Exception ex) {
            ex.printStackTrace();
            throw new AppException(ErrorCode.BAD_REQUEST, "QC Pass error: " + ex.getClass().getName() + " -> " + ex.getMessage());
        }
    }

    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DefectReportResponse> reportDefectMultipart(
            @PathVariable Long id,
            @RequestPart(value = "request", required = false) String requestJson,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos,
            HttpServletRequest request) {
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
                    if (param != null) {
                        body = objectMapper.readValue(param, new TypeReference<Map<String, Object>>() {});
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse request part JSON: {}", e.getMessage());
        }
        return ApiResponse.ok(processReportDefect(id, body));
    }

    @PostMapping(value = "/{id}/defect-reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<DefectReportResponse> reportDefectJson(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(processReportDefect(id, body));
    }

    private DefectReportResponse processReportDefect(Long id, Map<String, Object> body) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(id);
        if (lenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "No job lens found for this job");
        }

        String eyeVal = body.get("eye") != null ? body.get("eye").toString() : null;
        JobLens lens = lenses.stream()
                .filter(l -> l.getOrderEye() != null && l.getOrderEye().getSide() != null && l.getOrderEye().getSide().name().equalsIgnoreCase(eyeVal))
                .findFirst()
                .orElse(lenses.get(0));

        Long defectCodeId = body.get("defectCodeId") != null ? Long.valueOf(body.get("defectCodeId").toString()) : 1L;
        Long originStageId = body.get("originStageId") != null ? Long.valueOf(body.get("originStageId").toString()) : 2L;
        String description = body.get("description") != null ? body.get("description").toString() : "Defect reported";
        Long employeeId = SecurityUtils.getCurrentUserId().orElse(1L);

        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(id);
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS
                        || e.getStatus() == StageExecutionStatus.NOT_STARTED)
                .findFirst()
                .orElse(null);

        boolean isQc = body.containsKey("qcRecommendation")
                || (current != null && current.getStage() != null && (current.getStage().getStageNo() == 3 || current.getStage().getStageNo() == 7));
        DefectReport report;
        if (isQc) {
            QcCheckpoint cp = (current != null && current.getStage() != null && current.getStage().getStageNo() == 7)
                    ? QcCheckpoint.QC2
                    : QcCheckpoint.QC1;
            report = qcInspectionService.submitQcFail(lens.getId(), cp, java.math.BigDecimal.ZERO,
                    java.math.BigDecimal.ZERO, 0, defectCodeId, originStageId, description, employeeId);
        } else {
            report = qcInspectionService.submitWorkerDefectReport(lens.getId(), defectCodeId, originStageId,
                    description, employeeId);
        }

        // Set responsible worker, eye and qcRecommendation
        Long responsibleEmployeeId = null;
        if (body.get("responsibleEmployeeId") != null) {
            try {
                responsibleEmployeeId = Long.valueOf(body.get("responsibleEmployeeId").toString());
            } catch (Exception ignored) {}
        } else if (body.get("responsibleWorkerId") != null) {
            try {
                responsibleEmployeeId = Long.valueOf(body.get("responsibleWorkerId").toString());
            } catch (Exception ignored) {}
        }
        if (responsibleEmployeeId != null) {
            Employee responsibleWorker = employeeRepository.findById(responsibleEmployeeId).orElse(null);
            report.setResponsibleWorker(responsibleWorker);
        }

        String qcRecommendation = body.get("qcRecommendation") != null ? body.get("qcRecommendation").toString().trim() : null;
        if (qcRecommendation != null && !qcRecommendation.isBlank()) {
            report.setQcRecommendation(qcRecommendation.toUpperCase());
        }

        if (eyeVal != null && !eyeVal.isBlank()) {
            report.setEye(eyeVal.toUpperCase());
        }
        defectReportRepository.save(report);

        // If eye is BOTH, set fail status for all lenses of this job
        if ("BOTH".equalsIgnoreCase(eyeVal)) {
            LensStatus failStatus = (current != null && current.getStage() != null && current.getStage().getStageNo() == 7)
                    ? LensStatus.FAIL_2 : LensStatus.FAIL_1;
            for (JobLens l : lenses) {
                l.setLensStatus(failStatus);
                jobLensRepository.save(l);
            }
        }

        // Stop current job & execution safely meeting DB constraints
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);
        if (current != null) {
            Employee inspector = employeeRepository.findById(employeeId).orElse(null);
            if (current.getWorker() == null && inspector != null) {
                current.setWorker(inspector);
            }
            if (current.getStartedAt() == null) {
                current.setStartedAt(java.time.LocalDateTime.now());
            }
            current.setStatus(StageExecutionStatus.STOPPED);
            current.setStopReason(description);
            stageExecutionRepository.save(current);
        }

        return DefectReportResponse.from(report);
    }

    @PostMapping("/batch-start")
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
    public ApiResponse<List<JobResponse>> batchComplete(@RequestBody BatchCompleteRequest request) {
        List<JobResponse> responses = new ArrayList<>();
        if (request.getItems() != null) {
            for (BatchCompleteRequest.BatchCompleteItemRequest item : request.getItems()) {
                responses.add(completeJob(item.getJobId(), null).getData());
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

        String stageCode = current != null && current.getStage() != null ? switch (current.getStage().getStageNo()) {
            case 1 -> "PREPARATION";
            case 2 -> "SURFACE";
            case 3 -> "QC1";
            case 4 -> "HARD_COAT";
            case 5 -> "AR_COAT";
            case 6 -> "PRINTING";
            case 7 -> "QC2";
            case 8 -> "PACKING";
            default -> "STAGE_" + current.getStage().getStageNo();
        } : "PREPARATION";

        JobStageResponse stageResp = current != null && current.getStage() != null ? JobStageResponse.builder()
                .id(current.getStage().getId())
                .stageCode(stageCode)
                .stageName(current.getStage().getName())
                .seqNo(current.getSeq())
                .build() : null;

        String qcGate = null;
        if (current != null && current.getStage() != null) {
            if (current.getStage().getStageNo() == 3)
                qcGate = "QC1";
            else if (current.getStage().getStageNo() == 7)
                qcGate = "QC2";
        }

        String status;
        if (job.getStatus() == ProductionJobStatus.COMPLETED) {
            status = "FINISHED";
        } else if (job.getStatus() == ProductionJobStatus.STOPPED) {
            status = "STOPPED";
        } else if (current != null && current.getStage() != null &&
                (current.getStage().getStageNo() == 3 || current.getStage().getStageNo() == 7) &&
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
                .qcGate(qcGate)
                .owner(owner)
                .startedAt(current != null ? current.getStartedAt() : null)
                .finishedAt(current != null ? current.getCompletedAt() : null)
                .arCoated(executions.stream()
                        .anyMatch(e -> e.getStage() != null && e.getStage().getStageNo() == 5
                                && e.getStatus() == StageExecutionStatus.FINISHED))
                .hasPendingChangeRequest(false)
                .hasOpenDefect(false)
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
                .qcGate(base.getQcGate())
                .owner(base.getOwner())
                .startedAt(base.getStartedAt())
                .finishedAt(base.getFinishedAt())
                .arCoated(base.isArCoated())
                .hasPendingChangeRequest(base.isHasPendingChangeRequest())
                .hasOpenDefect(base.isHasOpenDefect())
                .coatingName(coatingName)
                .skipArCoat(skipAr)
                .refractiveIndex(refIndex)
                .prescription(prescription)
                .blankCode(null)
                .routeStageIds(routeStageIds)
                .replacesJob(null)
                .replacedBy(null)
                .reworkCount(job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .build();
    }
}
