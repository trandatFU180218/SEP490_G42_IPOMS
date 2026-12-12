package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobLensResponse;
import vn.ipoms.dto.response.production.JobOwnerResponse;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.service.quality.QcInspectionService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobOperationServiceImpl implements JobOperationService {

    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final EmployeeRepository employeeRepository;
    private final DefectReportRepository defectReportRepository;
    private final LabDispositionRepository labDispositionRepository;
    private final WorkerStationService workerStationService;
    private final QcInspectionService qcInspectionService;

    @Override
    @Transactional(readOnly = true)
    public Page<JobResponse> getJobs(
            String code,
            String keyword,
            String ids,
            String statusCodes,
            String displayStatuses,
            Long orderId,
            Pageable pageable) {

        List<ProductionJob> allJobs = productionJobRepository.findAll();
        if (code != null && !code.isBlank()) {
            // A remake keeps the JOB number (GBR-LL-18): scanning must resolve to the
            // active attempt, not an old stopped one.
            allJobs = allJobs.stream()
                    .filter(job -> code.equalsIgnoreCase(job.getJobNo()))
                    .sorted(Comparator.comparing(ProductionJob::isJobActive).reversed()
                            .thenComparing(ProductionJob::getAttemptNo, Comparator.reverseOrder()))
                    .limit(1)
                    .toList();
        } else {
            // Deduplicate by jobNo so old inactive attempts don't clutter the job list with duplicate entries
            Map<String, ProductionJob> latestByJobNo = new LinkedHashMap<>();
            allJobs.stream()
                    .sorted(Comparator.comparing(ProductionJob::isJobActive)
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
                        boolean matchOrder = job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null
                                && job.getOrderItem().getRxOrder().getOrderCode() != null
                                && job.getOrderItem().getRxOrder().getOrderCode().toLowerCase().contains(pattern);
                        if (!matchJobNo && !matchOrder) {
                            return false;
                        }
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
                        if (!resolvedIds.contains(job.getId())) {
                            return false;
                        }
                    }
                    if (orderId != null) {
                        if (job.getOrderItem() == null || job.getOrderItem().getRxOrder() == null
                                || !Objects.equals(job.getOrderItem().getRxOrder().getId(), orderId)) {
                            return false;
                        }
                    }
                    return true;
                })
                .map(this::mapToJobResponse)
                .filter(jobResp -> {
                    String effectiveStatuses = (displayStatuses != null && !displayStatuses.isBlank())
                            ? displayStatuses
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
        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public JobDetailResponse getJobDetail(Long id) {
        ProductionJob job = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapToJobDetailResponse(job);
    }

    @Override
    @Transactional
    public JobResponse startJob(Long id, Long userId) {
        Long employeeId = resolveEmployeeId(userId);
        workerStationService.startJob(id, employeeId);
        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapToJobResponse(updated);
    }

    @Override
    @Transactional
    public JobResponse completeJob(Long id, Long userId) {
        Long employeeId = resolveEmployeeId(userId);
        workerStationService.completeJob(id, employeeId);
        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapToJobResponse(updated);
    }

    @Override
    @Transactional
    public JobResponse qcPass(Long id, Long userId, Map<String, Object> body) {
        Long employeeId = resolveEmployeeId(userId);
        ProductionJob updated = qcInspectionService.passJobQc(id, employeeId, body);
        return mapToJobResponse(updated);
    }

    @Override
    @Transactional
    public List<JobResponse> batchStart(BatchStartRequest request, Long userId) {
        List<JobResponse> responses = new ArrayList<>();
        if (request != null && request.getJobIds() != null) {
            for (Long id : request.getJobIds()) {
                responses.add(startJob(id, userId));
            }
        }
        return responses;
    }

    @Override
    @Transactional
    public List<JobResponse> batchComplete(BatchCompleteRequest request, Long userId) {
        List<JobResponse> responses = new ArrayList<>();
        if (request != null && request.getJobIds() != null && !request.getJobIds().isEmpty()) {
            for (Long jobId : request.getJobIds()) {
                responses.add(completeJob(jobId, userId));
            }
        } else if (request != null && request.getItems() != null) {
            for (BatchCompleteRequest.BatchCompleteItemRequest item : request.getItems()) {
                if (item.getJobId() != null) {
                    responses.add(completeJob(item.getJobId(), userId));
                }
            }
        }
        return responses;
    }

    private Long resolveEmployeeId(Long userId) {
        Employee employee = employeeRepository.findByUserId(userId)
                .orElseGet(() -> employeeRepository.findById(userId).orElse(null));
        return employee != null ? employee.getId() : 1L;
    }

    private JobResponse mapToJobResponse(ProductionJob job) {
        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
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
        List<JobLens> activeJobLenses = jobLenses.stream()
                .filter(StageExecutionPolicy::isActionableLens)
                .toList();
        List<JobLens> statusSourceLenses = activeJobLenses.isEmpty() ? jobLenses : activeJobLenses;
        boolean hasWaitingQc1 = statusSourceLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC1);
        boolean hasWaitingQc2 = statusSourceLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.WAITING_QC2);
        boolean hasConfirmedFail = statusSourceLenses.stream()
                .anyMatch(l -> l.getLensStatus() == LensStatus.FAIL_1 || l.getLensStatus() == LensStatus.FAIL_2);
        boolean hasCancelled = jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.CANCELLED);
        boolean hasRemade = activeJobLenses.isEmpty()
                && jobLenses.stream().anyMatch(l -> l.getLensStatus() == LensStatus.REMADE);

        List<DefectReport> defectReports = defectReportRepository
                .findByProductionJobIdOrderByReportedAtDesc(job.getId());
        boolean hasOpenDefect = defectReports.stream()
                .anyMatch(dr -> labDispositionRepository.findByDefectReportId(dr.getId()).isEmpty());

        String stageName = (current != null && current.getStage() != null && current.getStage().getName() != null)
                ? current.getStage().getName().trim()
                : "";
        String stageCode = resolveStageCode(current, stageName);

        JobStageResponse stageResp = current != null && current.getStage() != null ? JobStageResponse.builder()
                .id(current.getStage().getId())
                .stageCode(stageCode)
                .stageName(current.getStage().getName())
                .seqNo(current.getSeq())
                .stageNo(current.getStage().getStageNo())
                .build() : null;

        String qcGate = null;
        if (hasWaitingQc1) {
            qcGate = "QC1";
        } else if (hasWaitingQc2) {
            qcGate = "QC2";
        } else if (current != null && current.getStage() != null) {
            if ("QC1".equalsIgnoreCase(current.getStage().getName())) {
                qcGate = "QC1";
            } else if ("QC2".equalsIgnoreCase(current.getStage().getName())) {
                qcGate = "QC2";
            }
        }

        String status = resolveDisplayStatus(job, current, hasOpenDefect, hasConfirmedFail,
                hasWaitingQc1, hasWaitingQc2, hasCancelled, hasRemade);

        JobOwnerResponse owner = current != null && current.getWorker() != null ? JobOwnerResponse.builder()
                .employeeId(current.getWorker().getId())
                .name(current.getWorker().getFullName())
                .build() : null;

        List<String> eyes = !jobLenses.isEmpty()
                ? jobLenses.stream()
                        .map(l -> l.getOrderEye() != null && l.getOrderEye().getSide() != null
                                ? l.getOrderEye().getSide().name()
                                : "L")
                        .distinct()
                        .toList()
                : (job.getOrderItem() != null && job.getOrderItem().getEyes() != null
                        ? job.getOrderItem().getEyes().stream().map(e -> e.getSide() != null ? e.getSide().name() : "L").toList()
                        : List.of("R", "L"));

        String lensName = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null
                ? job.getOrderItem().getLensProduct().getNameDaisy()
                : "Standard RX Lens";

        String jobStatusStr = job.getStatus() != null ? job.getStatus().name() : "ACTIVE";
        String stageStatusStr = current != null && current.getStatus() != null
                ? current.getStatus().name()
                : "NOT_STARTED";
        String lensStatusStr = !jobLenses.isEmpty() && jobLenses.get(0).getLensStatus() != null
                ? jobLenses.get(0).getLensStatus().name()
                : (current != null && current.getStatus() == StageExecutionStatus.FINISHED ? "READY_TO_DELIVERY"
                        : "IN_PRODUCTION");
        List<JobLensResponse> lensResponses = jobLenses.stream()
                .sorted(Comparator.comparing(l -> l.getOrderEye() != null && l.getOrderEye().getSide() != null
                        ? l.getOrderEye().getSide().ordinal()
                        : 0))
                .map(l -> JobLensResponse.builder()
                        .eye(l.getOrderEye() != null && l.getOrderEye().getSide() != null
                                ? l.getOrderEye().getSide().name()
                                : "L")
                        .lensStatus(l.getLensStatus() != null ? l.getLensStatus().name() : "IN_PRODUCTION")
                        .build())
                .toList();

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
                .lenses(lensResponses)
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

    private String resolveStageCode(StageExecution current, String stageName) {
        if ("Surface".equalsIgnoreCase(stageName)) return "SURFACE";
        if ("Hard Coat".equalsIgnoreCase(stageName)) return "HARD_COAT";
        if ("AR Coat".equalsIgnoreCase(stageName)) return "AR_COAT";
        if ("Printing & Packing".equalsIgnoreCase(stageName)
                || "Printing and Packing".equalsIgnoreCase(stageName)) return "PRINTING_PACKING";
        if ("Printing".equalsIgnoreCase(stageName)) return "PRINTING";
        if ("Packing".equalsIgnoreCase(stageName)) return "PACKING";
        if ("QC1".equalsIgnoreCase(stageName)) return "QC1";
        if ("QC2".equalsIgnoreCase(stageName)) return "QC2";
        if (current != null && current.getStage() != null) {
            return switch (current.getStage().getStageNo()) {
                case 1 -> "PREPARATION";
                case 2 -> "SURFACE";
                case 3 -> "HARD_COAT";
                case 4 -> "AR_COAT";
                case 5 -> "PRINTING_PACKING";
                default -> stageName.toUpperCase().replace(" ", "_");
            };
        }
        return "PREPARATION";
    }

    private String resolveDisplayStatus(
            ProductionJob job,
            StageExecution current,
            boolean hasAwaitingLabDecision,
            boolean hasConfirmedFail,
            boolean hasWaitingQc1,
            boolean hasWaitingQc2,
            boolean hasCancelled,
            boolean hasRemade) {
        if (job.getStatus() == ProductionJobStatus.COMPLETED) return "FINISHED";
        if (hasAwaitingLabDecision || hasConfirmedFail) return "FAIL";
        if (hasWaitingQc1 || hasWaitingQc2) return "WAITING_QC";
        if (hasCancelled) return "CANCELLED";
        if (hasRemade) return "REPLACED";
        if (job.getStatus() == ProductionJobStatus.STOPPED) return "STOPPED";
        if (current != null && current.getStage() != null
                && ("QC1".equalsIgnoreCase(current.getStage().getName())
                        || "QC2".equalsIgnoreCase(current.getStage().getName()))
                && current.getStatus() != StageExecutionStatus.FINISHED) {
            return "WAITING_QC";
        }
        if (current != null) {
            if (current.getStatus() == StageExecutionStatus.FINISHED) return "FINISHED";
            if (current.getStatus() == StageExecutionStatus.IN_PROCESS) return "IN_PROGRESS";
            if (current.getStatus() == StageExecutionStatus.STOPPED) return "STOPPED";
        }
        return "NOT_STARTED";
    }

    private JobDetailResponse mapToJobDetailResponse(ProductionJob job) {
        JobResponse base = mapToJobResponse(job);
        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));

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

        String coatingName = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null
                && job.getOrderItem().getLensProduct().getCoating() != null
                ? job.getOrderItem().getLensProduct().getCoating().getName()
                : null;

        boolean skipAr = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null
                && job.getOrderItem().getLensProduct().getCoating() != null
                && !job.getOrderItem().getLensProduct().getCoating().isHasArCoat();

        String refIndex = job.getOrderItem() != null && job.getOrderItem().getLensProduct() != null
                && job.getOrderItem().getLensProduct().getRefractiveIndex() != null
                && job.getOrderItem().getLensProduct().getRefractiveIndex().getIndexValue() != null
                ? job.getOrderItem().getLensProduct().getRefractiveIndex().getIndexValue().toString()
                : "1.56";

        List<Long> routeStageIds = executions.stream()
                .filter(e -> e.getStage() != null)
                .map(e -> e.getStage().getId())
                .distinct()
                .toList();

        String blankCode = jobLensRepository.findByProductionJobId(job.getId()).stream()
                .map(JobLens::getBlank)
                .filter(Objects::nonNull)
                .map(b -> b.getBlankCode())
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .collect(Collectors.joining(", "));
        if (blankCode.isEmpty()) {
            blankCode = null;
        }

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
                .lenses(base.getLenses())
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
                .blankCode(blankCode)
                .routeStageIds(routeStageIds)
                .orderStageIds(routeStageIds)
                .replacesJob(null)
                .replacedBy(null)
                .reworkCount(job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .build();
    }
}
