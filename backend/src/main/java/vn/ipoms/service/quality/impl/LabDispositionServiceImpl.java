package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.quality.LabDispositionService;
import vn.ipoms.service.quality.validator.LabDispositionValidator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LabDispositionServiceImpl implements LabDispositionService {

    /** lab_disposition needs at least 20 characters for a Cancelled decision (GBR-LL-21). */
    private static final String ITEM_CANCELLED_REASON = "Item cancelled by the decision on another defect report";

    private final LabDispositionRepository labDispositionRepository;
    private final DefectReportRepository defectReportRepository;
    private final ProductionStageRepository productionStageRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    @SuppressWarnings("unused") // Kept in constructor for backward compatibility with existing unit tests.
    private final BlankRepository blankRepository;
    private final UserRepository userRepository;
    private final ProductionJobRepository productionJobRepository;
    private final ProductionJobService productionJobService;
    private final OrderStateMachineService orderStateMachineService;

    @Override
    @Transactional
    public LabDisposition executeRework(Long defectReportId, Long returnStageId, String reason, Long labLeaderUserId) {
        return executeRework(defectReportId, returnStageId, null, reason, labLeaderUserId);
    }

    @Override
    @Transactional
    public LabDisposition executeRework(Long defectReportId, Long returnStageId, String eye, String reason, Long labLeaderUserId) {
        // 1. Validate
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);

        ProductionStage returnStage = productionStageRepository.findById(returnStageId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionJob job = report.getProductionJob();
        String targetEye = StageExecutionPolicy.normalizeEye(eye, report.getEye());

        if (returnStage.getStageNo() == null || (returnStage.getStageNo() != 2 && returnStage.getStageNo() != 3)) {
            LabDispositionValidator.requireReworkStageAndNotArCoated(returnStage, List.of(), targetEye);
        }
        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        LabDispositionValidator.requireReworkStageAndNotArCoated(returnStage, executions, targetEye);

        // 2. Execute: activate job, mark target eye REWORK, save disposition, append new DR-11 rework rows
        job.setStatus(ProductionJobStatus.ACTIVE);
        productionJobRepository.save(job);

        for (JobLens lens : jobLensRepository.findByProductionJobId(job.getId())) {
            if (StageExecutionPolicy.isActionableLens(lens) && StageExecutionPolicy.matchesEye(lens, targetEye)) {
                lens.setLensStatus(LensStatus.REWORK);
                jobLensRepository.save(lens);
            }
        }

        LabDisposition saved = labDispositionRepository.save(LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REWORK)
                .eye(targetEye)
                .returnStage(returnStage)
                .reason(reason)
                .decidedBy(labLeader)
                .build());

        appendReworkStageExecutions(job, executions, returnStage, targetEye, saved);

        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            Long orderId = job.getOrderItem().getRxOrder().getId();
            orderStateMachineService.transition(
                    orderId, OrderStatusCode.IN_PROCESS, "Rework approved for stage: " + returnStage.getName(), labLeaderUserId);
        }
        return saved;
    }

    @Override
    @Transactional
    public LabDisposition executeRemake(Long defectReportId, String newJobNo, String reason, Long labLeaderUserId) {
        return executeRemake(defectReportId, newJobNo, null, null, null, reason, labLeaderUserId);
    }

    @Override
    @Transactional
    public LabDisposition executeRemake(Long defectReportId, String newJobNo, Long blankId, List<Long> stageIds, String reason, Long labLeaderUserId) {
        return executeRemake(defectReportId, newJobNo, blankId, stageIds, null, reason, labLeaderUserId);
    }

    @Override
    @Transactional
    public LabDisposition executeRemake(Long defectReportId, String newJobNo, Long blankId, List<Long> stageIds, String eye, String reason, Long labLeaderUserId) {
        // 1. Validate
        LabDispositionValidator.requireJobNumber(newJobNo);
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);
        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();
        String reportEye = StageExecutionPolicy.normalizeEye(report.getEye(), StageExecutionPolicy.EYE_BOTH);
        String targetEye = StageExecutionPolicy.normalizeEye(eye, reportEye);
        LabDispositionValidator.requireReasonIfWidenedToBoth(reportEye, targetEye, reason);

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        boolean keepParentActive = hasRemainingInProgressEye(lenses, targetEye);

        Optional<ProductionJob> existingActive = productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(newJobNo);
        LabDispositionValidator.requireRemakeJobNumberAvailable(newJobNo, job, keepParentActive, existingActive);

        // 2. Execute: mark target eye REMADE, narrow parent job if other eye continues, create Remake job
        for (JobLens lens : lenses) {
            if (StageExecutionPolicy.matchesEye(lens, targetEye)) {
                lens.setLensStatus(LensStatus.REMADE);
                jobLensRepository.save(lens);
            }
        }

        if (keepParentActive) {
            narrowParentJobToRemainingEye(job, targetEye);
        }

        ProductionJob remakeJob = productionJobService.createRemakeJob(
                job.getId(), newJobNo, blankId, stageIds, targetEye, keepParentActive, labLeaderUserId);

        LabDisposition saved = labDispositionRepository.save(LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REMAKE)
                .eye(targetEye)
                .remakeJob(remakeJob)
                .reason(reason)
                .decidedBy(labLeader)
                .build());

        Long orderId = job.getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.IN_PROCESS, "Remake job created: " + newJobNo, labLeaderUserId);
        return saved;
    }

    @Override
    @Transactional
    public LabDisposition executeReject(Long defectReportId, String reason, Long labLeaderUserId) {
        return executeReject(defectReportId, null, reason, labLeaderUserId);
    }

    @Override
    @Transactional
    public LabDisposition executeReject(Long defectReportId, String eye, String reason, Long labLeaderUserId) {
        // 1. Validate
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);
        LabDispositionValidator.requireRejectReason(reason);

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        // 2. Execute: stop whole item, save CANCELLED disposition, close sibling reports, settle order
        ProductionJob job = report.getProductionJob();
        String targetEye = StageExecutionPolicy.normalizeEye(eye, report.getEye());
        List<ProductionJob> itemJobs = cancelItem(job);

        LabDisposition saved = labDispositionRepository.save(LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.CANCELLED)
                .eye(targetEye)
                .reason(reason)
                .decidedBy(labLeader)
                .build());

        closeOtherOpenReports(itemJobs, report, labLeader);
        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            settleOrderAfterItemCancelled(job.getOrderItem().getRxOrder(), reason, labLeaderUserId);
        }
        return saved;
    }

    private void appendReworkStageExecutions(
            ProductionJob job,
            List<StageExecution> allExecutions,
            ProductionStage returnStage,
            String targetEye,
            LabDisposition disposition) {

        List<StageExecution> latestExecs = StageExecutionPolicy.currentRows(allExecutions, targetEye);
        StageExecution returnExec = null;
        for (StageExecution exec : latestExecs) {
            if (exec.getStage() != null && exec.getStage().getId().equals(returnStage.getId())) {
                returnExec = exec;
                break;
            }
        }
        int returnSeq = (returnExec != null && returnExec.getSeq() != null)
                ? returnExec.getSeq() : returnStage.getStageNo();

        int lastTouchedSeq = -1;
        for (StageExecution exec : latestExecs) {
            if (exec.getSeq() != null && exec.getSeq() >= returnSeq
                    && (exec.getStatus() == StageExecutionStatus.FINISHED
                            || exec.getStatus() == StageExecutionStatus.STOPPED
                            || exec.getStatus() == StageExecutionStatus.IN_PROCESS)
                    && exec.getSeq() > lastTouchedSeq) {
                lastTouchedSeq = exec.getSeq();
            }
        }

        if (lastTouchedSeq >= returnSeq) {
            for (StageExecution latest : latestExecs) {
                if (latest.getSeq() != null && latest.getSeq() >= returnSeq && latest.getSeq() <= lastTouchedSeq) {
                    stageExecutionRepository.save(StageExecution.builder()
                            .productionJob(job)
                            .stage(latest.getStage())
                            .seq(latest.getSeq())
                            .eye(targetEye)
                            .status(StageExecutionStatus.NOT_STARTED)
                            .rework(true)
                            .labDisposition(disposition)
                            .ngQty(0)
                            .build());
                }
            }
        } else if (returnExec == null) {
            stageExecutionRepository.save(StageExecution.builder()
                    .productionJob(job)
                    .stage(returnStage)
                    .seq(returnSeq)
                    .eye(targetEye)
                    .status(StageExecutionStatus.NOT_STARTED)
                    .rework(true)
                    .labDisposition(disposition)
                    .ngQty(0)
                    .build());
        }
    }

    private boolean hasRemainingInProgressEye(List<JobLens> lenses, String targetEye) {
        for (JobLens lens : lenses) {
            if (StageExecutionPolicy.matchesEye(lens, targetEye)) {
                continue;
            }
            if (StageExecutionPolicy.isActionableLens(lens)
                    && lens.getLensStatus() != LensStatus.PASS_2
                    && lens.getLensStatus() != LensStatus.READY_TO_DELIVERY
                    && lens.getLensStatus() != LensStatus.DELIVERED) {
                return true;
            }
        }
        return false;
    }

    private void narrowParentJobToRemainingEye(ProductionJob job, String targetEye) {
        job.setStatus(ProductionJobStatus.ACTIVE);
        job.setJobActive(true);
        productionJobRepository.save(job);

        String remainingEye = StageExecutionPolicy.EYE_RIGHT.equals(targetEye)
                ? StageExecutionPolicy.EYE_LEFT
                : StageExecutionPolicy.EYE_RIGHT;
        List<StageExecution> parentLatest = StageExecutionPolicy.currentRows(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()), remainingEye);
        for (StageExecution exec : parentLatest) {
            if (exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                exec.setEye(remainingEye);
                stageExecutionRepository.save(exec);
            }
        }
    }

    private List<ProductionJob> cancelItem(ProductionJob failedJob) {
        Map<Long, ProductionJob> itemJobs = new LinkedHashMap<>();
        itemJobs.put(failedJob.getId(), failedJob);
        if (failedJob.getOrderItem() != null) {
            for (ProductionJob itemJob : productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(failedJob.getOrderItem().getId())) {
                itemJobs.putIfAbsent(itemJob.getId(), itemJob);
            }
        }
        for (ProductionJob itemJob : itemJobs.values()) {
            for (JobLens lens : jobLensRepository.findByProductionJobId(itemJob.getId())) {
                if (StageExecutionPolicy.isActionableLens(lens)) {
                    lens.setLensStatus(LensStatus.CANCELLED);
                    jobLensRepository.save(lens);
                }
            }
            if (!itemJob.isJobActive() && itemJob != failedJob) {
                continue;
            }
            itemJob.setStatus(ProductionJobStatus.STOPPED);
            itemJob.setJobActive(false);
            productionJobRepository.save(itemJob);
            for (StageExecution exec : stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(itemJob.getId())) {
                if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                    exec.setStatus(StageExecutionStatus.STOPPED);
                    exec.setStopReason("DEFECT_CANCELLED");
                    exec.setCompletedAt(LocalDateTime.now());
                    stageExecutionRepository.save(exec);
                }
            }
        }
        return List.copyOf(itemJobs.values());
    }

    private void requireItemNotCancelled(DefectReport report) {
        OrderItem item = report.getProductionJob() == null ? null : report.getProductionJob().getOrderItem();
        if (item != null) {
            LabDispositionValidator.requireItemNotCancelled(
                    jobLensRepository.findByProductionJobOrderItemId(item.getId()));
        }
    }

    private void closeOtherOpenReports(List<ProductionJob> itemJobs, DefectReport decided, User labLeader) {
        for (ProductionJob itemJob : itemJobs) {
            for (DefectReport other : defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(itemJob.getId())) {
                if (other.getId().equals(decided.getId())
                        || labDispositionRepository.findByDefectReportId(other.getId()).isPresent()) {
                    continue;
                }
                labDispositionRepository.save(LabDisposition.builder()
                        .defectReport(other)
                        .decision(DispositionDecision.CANCELLED)
                        .eye(StageExecutionPolicy.normalizeEye(other.getEye(), StageExecutionPolicy.EYE_BOTH))
                        .reason(ITEM_CANCELLED_REASON)
                        .decidedBy(labLeader)
                        .build());
            }
        }
    }

    private void settleOrderAfterItemCancelled(RxOrder order, String reason, Long userId) {
        List<ProductionJob> orderJobs = productionJobRepository.findByRxOrderId(order.getId());
        List<ProductionJob> remaining = new ArrayList<>();
        Set<Long> remainingItemIds = new HashSet<>();
        for (ProductionJob job : orderJobs) {
            if (job.isJobActive()) {
                remaining.add(job);
                remainingItemIds.add(job.getOrderItem().getId());
            }
        }
        if (remaining.isEmpty()) {
            order.setCloseReason(reason);
            orderStateMachineService.transition(order.getId(), OrderStatusCode.CANCELLED, reason, userId);
            return;
        }

        List<JobLens> candidateLenses = new ArrayList<>();
        for (ProductionJob job : orderJobs) {
            if (remainingItemIds.contains(job.getOrderItem().getId())) {
                candidateLenses.addAll(jobLensRepository.findByProductionJobId(job.getId()));
            }
        }
        List<JobLens> remainingLenses = StageExecutionPolicy.effectiveLenses(candidateLenses);
        if (remainingLenses.isEmpty()) {
            return;
        }
        for (JobLens lens : remainingLenses) {
            if (lens.getLensStatus() != LensStatus.READY_TO_DELIVERY) {
                return;
            }
        }
        for (ProductionJob job : remaining) {
            job.setStatus(ProductionJobStatus.COMPLETED);
        }
        productionJobRepository.saveAll(remaining);
        orderStateMachineService.transition(order.getId(), OrderStatusCode.READY_TO_DELIVERY,
                "Item cancelled; the remaining items are ready for delivery", userId);
    }
}
