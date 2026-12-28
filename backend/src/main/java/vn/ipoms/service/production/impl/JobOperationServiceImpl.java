package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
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
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.WorkerStationService;
import vn.ipoms.service.quality.QcInspectionService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class JobOperationServiceImpl implements JobOperationService {

    private static final List<Long> NO_ID_FILTER = List.of(-1L);

    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final EmployeeRepository employeeRepository;
    private final DefectReportRepository defectReportRepository;
    @SuppressWarnings("unused") // Kept in constructor for backward compatibility with existing unit tests.
    private final LabDispositionRepository labDispositionRepository;
    private final WorkerStationService workerStationService;
    private final QcInspectionService qcInspectionService;

    @Override
    @Transactional(readOnly = true)
    public Page<JobResponse> getJobs(
            String code,
            String keyword,
            List<Long> ids,
            List<String> statusCodes,
            List<String> displayStatuses,
            Long orderId,
            Pageable pageable) {

        Pageable clamped = ProductionPageHelper.clamp(pageable);
        List<String> statusFilter = ProductionPageHelper.normalizeTokens(
                displayStatuses != null && !displayStatuses.isEmpty() ? displayStatuses : statusCodes);

        // 1. Direct barcode scan by exact JOB number: active attempt wins over stopped history.
        if (code != null && !code.isBlank()) {
            List<ProductionJob> matches = productionJobRepository
                    .findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc(code.trim());
            if (matches.isEmpty()) {
                return Page.empty(clamped);
            }
            List<JobResponse> mapped = mapToJobResponses(List.of(matches.get(0)));
            List<JobResponse> filtered = filterByDisplayStatus(mapped, statusFilter);
            return new PageImpl<>(ProductionPageHelper.slice(filtered, clamped), clamped, filtered.size());
        }

        // 2. Resolve requested JOB IDs once in batch (replaces inactive attempts with active ones).
        boolean filterByIds = ids != null && !ids.isEmpty();
        List<Long> resolvedIds = NO_ID_FILTER;
        if (filterByIds) {
            resolvedIds = resolveActiveJobIds(ids);
            if (resolvedIds.isEmpty()) {
                return Page.empty(clamped);
            }
        }

        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);

        // 3. No derived display-status filter: paginate directly in DB, then batch-load children for 1 page.
        if (statusFilter.isEmpty()) {
            Page<ProductionJob> page = productionJobRepository.searchLatestJobs(
                    orderId, keywordPattern, filterByIds, resolvedIds, ProductionPageHelper.unsorted(clamped));
            List<JobResponse> content = mapToJobResponses(page.getContent());
            return new PageImpl<>(content, clamped, page.getTotalElements());
        }

        // 4. With derived display-status filter: DB narrows candidates first, then 3 batch queries load children.
        List<ProductionJob> candidates = productionJobRepository.findLatestJobs(
                orderId, keywordPattern, filterByIds, resolvedIds);
        List<JobResponse> filtered = filterByDisplayStatus(mapToJobResponses(candidates), statusFilter);
        return new PageImpl<>(ProductionPageHelper.slice(filtered, clamped), clamped, filtered.size());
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
        requireEmployeeOf(userId);
        workerStationService.startJob(id, userId);
        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapSingleJobResponse(updated);
    }

    @Override
    @Transactional
    public JobResponse completeJob(Long id, Long userId) {
        requireEmployeeOf(userId);
        workerStationService.completeJob(id, userId);
        ProductionJob updated = productionJobRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        return mapSingleJobResponse(updated);
    }

    @Override
    @Transactional
    public JobResponse qcPass(Long id, Long userId, QcJobPassRequest request) {
        Employee inspector = requireEmployeeOf(userId);
        ProductionJob updated = qcInspectionService.passJobQc(id, inspector.getId(), request);
        return mapSingleJobResponse(updated);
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
        if (request == null) {
            return responses;
        }
        if (request.getJobIds() != null && !request.getJobIds().isEmpty()) {
            for (Long jobId : request.getJobIds()) {
                responses.add(completeJob(jobId, userId));
            }
        } else if (request.getItems() != null) {
            for (BatchCompleteRequest.BatchCompleteItemRequest item : request.getItems()) {
                if (item.getJobId() != null) {
                    responses.add(completeJob(item.getJobId(), userId));
                }
            }
        }
        return responses;
    }

    /** The employee linked to the signed-in account; an account without one may not record factory work. */
    private Employee requireEmployeeOf(Long userId) {
        return employeeRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
    }

    /** Resolves job IDs in 2 batch queries, swapping stopped attempts for their active successor. */
    private List<Long> resolveActiveJobIds(List<Long> requested) {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductionJob> jobsById = new HashMap<>();
        Set<Long> inactiveOrderItemIds = new LinkedHashSet<>();
        for (ProductionJob pj : productionJobRepository.findAllById(requested)) {
            jobsById.put(pj.getId(), pj);
            if (!pj.isJobActive() && pj.getOrderItem() != null) {
                inactiveOrderItemIds.add(pj.getOrderItem().getId());
            }
        }

        Map<Long, Long> activeJobByItem = new HashMap<>();
        if (!inactiveOrderItemIds.isEmpty()) {
            for (ProductionJob active : productionJobRepository.findByOrderItemIdInAndJobActiveTrue(inactiveOrderItemIds)) {
                if (active.getOrderItem() != null) {
                    activeJobByItem.putIfAbsent(active.getOrderItem().getId(), active.getId());
                }
            }
        }

        List<Long> resolved = new ArrayList<>(requested.size());
        for (Long id : requested) {
            ProductionJob pj = jobsById.get(id);
            if (pj != null && !pj.isJobActive() && pj.getOrderItem() != null) {
                resolved.add(activeJobByItem.getOrDefault(pj.getOrderItem().getId(), id));
            } else {
                resolved.add(id);
            }
        }
        return resolved;
    }

    private List<JobResponse> filterByDisplayStatus(List<JobResponse> responses, List<String> statusFilter) {
        if (statusFilter.isEmpty()) {
            return responses;
        }
        List<JobResponse> matched = new ArrayList<>();
        for (JobResponse resp : responses) {
            if (statusFilter.contains(resp.getStatus())) {
                matched.add(resp);
            }
        }
        return matched;
    }

    /** Batch-maps a list of jobs using 3 fixed SQL queries instead of N+1 per job. */
    private List<JobResponse> mapToJobResponses(List<ProductionJob> jobs) {
        if (jobs.isEmpty()) {
            return List.of();
        }
        List<Long> jobIds = new ArrayList<>(jobs.size());
        for (ProductionJob job : jobs) {
            jobIds.add(job.getId());
        }

        Map<Long, List<StageExecution>> execsByJob = new HashMap<>();
        for (StageExecution exec : stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(jobIds)) {
            execsByJob.computeIfAbsent(exec.getProductionJob().getId(), k -> new ArrayList<>()).add(exec);
        }

        Map<Long, List<JobLens>> lensesByJob = new HashMap<>();
        for (JobLens lens : jobLensRepository.findByProductionJobIdIn(jobIds)) {
            lensesByJob.computeIfAbsent(lens.getProductionJob().getId(), k -> new ArrayList<>()).add(lens);
        }

        Set<Long> jobsWithOpenDefect = new HashSet<>(defectReportRepository.findJobIdsWithOpenDefect(jobIds));

        List<JobResponse> result = new ArrayList<>(jobs.size());
        for (ProductionJob job : jobs) {
            List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(
                    execsByJob.getOrDefault(job.getId(), List.of()));
            List<JobLens> jobLenses = lensesByJob.getOrDefault(job.getId(), List.of());
            boolean hasOpenDefect = jobsWithOpenDefect.contains(job.getId());
            result.add(buildJobResponse(job, latestExecs, jobLenses, hasOpenDefect));
        }
        return result;
    }

    private JobResponse mapSingleJobResponse(ProductionJob job) {
        List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean hasOpenDefect = defectReportRepository.existsOpenByProductionJobId(job.getId());
        return buildJobResponse(job, latestExecs, jobLenses, hasOpenDefect);
    }

    private JobResponse buildJobResponse(
            ProductionJob job,
            List<StageExecution> executions,
            List<JobLens> jobLenses,
            boolean hasOpenDefect) {

        StageExecution current = pickCurrentExecution(job, executions);

        List<JobLens> activeJobLenses = new ArrayList<>();
        boolean hasCancelled = false;
        boolean anyRemade = false;
        for (JobLens lens : jobLenses) {
            if (StageExecutionPolicy.isActionableLens(lens)) {
                activeJobLenses.add(lens);
            }
            if (lens.getLensStatus() == LensStatus.CANCELLED) {
                hasCancelled = true;
            } else if (lens.getLensStatus() == LensStatus.REMADE) {
                anyRemade = true;
            }
        }
        List<JobLens> statusSourceLenses = activeJobLenses.isEmpty() ? jobLenses : activeJobLenses;
        boolean hasWaitingQc1 = false;
        boolean hasWaitingQc2 = false;
        boolean hasConfirmedFail = false;
        for (JobLens lens : statusSourceLenses) {
            LensStatus st = lens.getLensStatus();
            if (st == LensStatus.WAITING_QC1) hasWaitingQc1 = true;
            else if (st == LensStatus.WAITING_QC2) hasWaitingQc2 = true;
            else if (st == LensStatus.FAIL_1 || st == LensStatus.FAIL_2) hasConfirmedFail = true;
        }
        boolean hasRemade = activeJobLenses.isEmpty() && anyRemade;

        JobStageResponse stageResp = null;
        if (current != null && current.getStage() != null) {
            stageResp = JobStageResponse.builder()
                    .id(current.getStage().getId())
                    .stageCode(ProductionPageHelper.resolveStageCode(current.getStage()))
                    .stageName(current.getStage().getName())
                    .seqNo(current.getSeq())
                    .stageNo(current.getStage().getStageNo())
                    .build();
        }

        String qcGate = resolveQcGate(current, hasWaitingQc1, hasWaitingQc2);
        String status = resolveDisplayStatus(job, current, hasOpenDefect, hasConfirmedFail,
                hasWaitingQc1, hasWaitingQc2, hasCancelled, hasRemade);

        JobOwnerResponse owner = null;
        if (current != null && current.getWorker() != null) {
            owner = JobOwnerResponse.builder()
                    .employeeId(current.getWorker().getId())
                    .name(current.getWorker().getFullName())
                    .build();
        }

        OrderItem orderItem = job.getOrderItem();
        RxOrder order = orderItem != null ? orderItem.getRxOrder() : null;
        List<String> eyes = extractEyes(jobLenses, orderItem);
        String lensName = (orderItem != null && orderItem.getLensProduct() != null)
                ? orderItem.getLensProduct().getNameDaisy()
                : "Standard RX Lens";

        String jobStatusStr = job.getStatus() != null ? job.getStatus().name() : "ACTIVE";
        String stageStatusStr = (current != null && current.getStatus() != null)
                ? current.getStatus().name()
                : "NOT_STARTED";
        String lensStatusStr = !jobLenses.isEmpty() && jobLenses.get(0).getLensStatus() != null
                ? jobLenses.get(0).getLensStatus().name()
                : (current != null && current.getStatus() == StageExecutionStatus.FINISHED
                        ? "READY_TO_DELIVERY" : "IN_PRODUCTION");

        boolean arCoated = false;
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.FINISHED && exec.getStage() != null
                    && ("AR Coat".equalsIgnoreCase(exec.getStage().getName())
                            || Integer.valueOf(4).equals(exec.getStage().getStageNo()))) {
                arCoated = true;
                break;
            }
        }

        return JobResponse.builder()
                .id(job.getId())
                .jobNumber(job.getJobNo())
                .orderId(order != null ? order.getId() : null)
                .orderCode(order != null ? order.getOrderCode() : null)
                .orderStatus(order != null && order.getOrderStatus() != null
                        ? order.getOrderStatus().getCode() : "IN_PROCESS")
                .itemId(orderItem != null ? orderItem.getId() : null)
                .lensName(lensName)
                .eyes(eyes)
                .lensCount(eyes.size())
                .stage(stageResp)
                .step(null)
                .status(status)
                .jobStatus(jobStatusStr)
                .stageStatus(stageStatusStr)
                .lensStatus(lensStatusStr)
                .lenses(buildLensResponses(jobLenses))
                .qcGate(qcGate)
                .owner(owner)
                .startedAt(current != null ? current.getStartedAt() : null)
                .finishedAt(current != null ? current.getCompletedAt() : null)
                .arCoated(arCoated)
                .hasPendingChangeRequest(false)
                .hasOpenDefect(hasOpenDefect)
                .build();
    }

    private StageExecution pickCurrentExecution(ProductionJob job, List<StageExecution> executions) {
        if (executions.isEmpty()) {
            return null;
        }
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                return exec;
            }
        }
        if (job.getStatus() == ProductionJobStatus.STOPPED) {
            for (StageExecution exec : executions) {
                if (exec.getStatus() == StageExecutionStatus.STOPPED) {
                    return exec;
                }
            }
        }
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                return exec;
            }
        }
        return executions.get(executions.size() - 1);
    }

    private String resolveQcGate(StageExecution current, boolean hasWaitingQc1, boolean hasWaitingQc2) {
        if (hasWaitingQc1) return "QC1";
        if (hasWaitingQc2) return "QC2";
        if (current != null && current.getStage() != null) {
            if ("QC1".equalsIgnoreCase(current.getStage().getName())) return "QC1";
            if ("QC2".equalsIgnoreCase(current.getStage().getName())) return "QC2";
        }
        return null;
    }

    private List<String> extractEyes(List<JobLens> jobLenses, OrderItem orderItem) {
        Set<String> eyes = new LinkedHashSet<>();
        if (!jobLenses.isEmpty()) {
            for (JobLens lens : jobLenses) {
                String side = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                        ? lens.getOrderEye().getSide().name() : "L";
                eyes.add(side);
            }
            return new ArrayList<>(eyes);
        }
        if (orderItem != null && orderItem.getEyes() != null) {
            List<String> orderEyes = new ArrayList<>();
            for (OrderEye eye : orderItem.getEyes()) {
                orderEyes.add(eye.getSide() != null ? eye.getSide().name() : "L");
            }
            return orderEyes;
        }
        return List.of("R", "L");
    }

    private List<JobLensResponse> buildLensResponses(List<JobLens> jobLenses) {
        List<JobLens> sorted = new ArrayList<>(jobLenses);
        sorted.sort(Comparator.comparingInt(l -> (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                ? l.getOrderEye().getSide().ordinal() : 0));
        List<JobLensResponse> responses = new ArrayList<>(sorted.size());
        for (JobLens lens : sorted) {
            responses.add(JobLensResponse.builder()
                    .eye(lens.getOrderEye() != null && lens.getOrderEye().getSide() != null
                            ? lens.getOrderEye().getSide().name() : "L")
                    .lensStatus(lens.getLensStatus() != null ? lens.getLensStatus().name() : "IN_PRODUCTION")
                    .build());
        }
        return responses;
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
        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean hasOpenDefect = defectReportRepository.existsOpenByProductionJobId(job.getId());
        JobResponse base = buildJobResponse(job, executions, jobLenses, hasOpenDefect);

        OrderItem orderItem = job.getOrderItem();
        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (orderItem != null && orderItem.getEyes() != null) {
            for (OrderEye eye : orderItem.getEyes()) {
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

        var product = orderItem != null ? orderItem.getLensProduct() : null;
        var coating = product != null ? product.getCoating() : null;
        String coatingName = coating != null ? coating.getName() : null;
        boolean skipAr = coating != null && !coating.isHasArCoat();
        String refIndex = (product != null && product.getRefractiveIndex() != null
                && product.getRefractiveIndex().getIndexValue() != null)
                ? product.getRefractiveIndex().getIndexValue().toString()
                : "1.56";

        Set<Long> routeStageIds = new LinkedHashSet<>();
        for (StageExecution exec : executions) {
            if (exec.getStage() != null) {
                routeStageIds.add(exec.getStage().getId());
            }
        }

        Set<String> blankCodes = new LinkedHashSet<>();
        for (JobLens lens : jobLenses) {
            if (lens.getBlank() != null && lens.getBlank().getBlankCode() != null
                    && !lens.getBlank().getBlankCode().isBlank()) {
                blankCodes.add(lens.getBlank().getBlankCode());
            }
        }
        String blankCode = blankCodes.isEmpty() ? null : String.join(", ", blankCodes);
        List<Long> stageIdList = new ArrayList<>(routeStageIds);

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
                .routeStageIds(stageIdList)
                .orderStageIds(stageIdList)
                .replacesJob(null)
                .replacedBy(null)
                .reworkCount(job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .build();
    }
}
