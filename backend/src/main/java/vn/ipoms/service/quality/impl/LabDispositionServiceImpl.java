package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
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
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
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
import vn.ipoms.service.production.CancelledOrderLine;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.quality.LabDispositionService;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);

        ProductionStage returnStage = productionStageRepository.findById(returnStageId)
                .orElseThrow(ResourceNotFoundException::new);

        if (returnStage.getStageNo() == null || (returnStage.getStageNo() != 2 && returnStage.getStageNo() != 3)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Chỉ cho phép Rework về công đoạn 2 (Surface) hoặc công đoạn 3 (Hard Coat)");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();
        String targetEye = StageExecutionPolicy.normalizeEye(eye, report.getEye());

        // Check if AR-Coated lens (Stage 4) already finished for this target eye
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        boolean arCoatFinished = executions.stream().anyMatch(e ->
                e.getStage() != null && e.getStage().getStageNo() != null && e.getStage().getStageNo() == 4
                        && e.getStatus() == StageExecutionStatus.FINISHED
                        && eyeOverlaps(e.getEye(), targetEye)
        );
        if (arCoatFinished) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đã qua phủ phản quang (AR Coat), không thể Rework mà phải làm lại (Remake) hoặc từ chối");
        }

        // 1. Activate Job
        job.setStatus(ProductionJobStatus.ACTIVE);
        productionJobRepository.save(job);

        // 2. Set only matching failed eye(s) to REWORK; untouched eye keeps its current status
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        for (JobLens l : lenses) {
            if (StageExecutionPolicy.isActionableLens(l) && StageExecutionPolicy.matchesEye(l, targetEye)) {
                l.setLensStatus(LensStatus.REWORK);
                jobLensRepository.save(l);
            }
        }

        // 3. Save LabDisposition first so new rework stage executions link to it
        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REWORK)
                .eye(targetEye)
                .returnStage(returnStage)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        // 4. DR-11: Never overwrite or delete historical stage_execution rows.
        // Create new NOT_STARTED rows linked to this disposition from returnStage through the last finished/stopped stage.
        // One current row per stage for the eye being reworked (the other eye keeps its own rows).
        List<StageExecution> latestExecs = StageExecutionPolicy.currentRows(executions, targetEye);
        StageExecution returnExec = latestExecs.stream()
                .filter(e -> e.getStage() != null && e.getStage().getId().equals(returnStageId))
                .findFirst()
                .orElse(null);

        int returnSeq = returnExec != null && returnExec.getSeq() != null
                ? returnExec.getSeq()
                : returnStage.getStageNo();

        int lastTouchedSeq = latestExecs.stream()
                .filter(e -> e.getSeq() != null && e.getSeq() >= returnSeq)
                .filter(e -> e.getStatus() == StageExecutionStatus.FINISHED
                        || e.getStatus() == StageExecutionStatus.STOPPED
                        || e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .mapToInt(StageExecution::getSeq)
                .max()
                .orElse(-1);

        if (lastTouchedSeq >= returnSeq) {
            for (StageExecution latest : latestExecs) {
                if (latest.getSeq() != null && latest.getSeq() >= returnSeq && latest.getSeq() <= lastTouchedSeq) {
                    StageExecution reworkRow = StageExecution.builder()
                            .productionJob(job)
                            .stage(latest.getStage())
                            .seq(latest.getSeq())
                            .eye(targetEye)
                            .status(StageExecutionStatus.NOT_STARTED)
                            .rework(true)
                            .labDisposition(saved)
                            .ngQty(0)
                            .build();
                    stageExecutionRepository.save(reworkRow);
                }
            }
        } else if (returnExec == null) {
            StageExecution reworkRow = StageExecution.builder()
                    .productionJob(job)
                    .stage(returnStage)
                    .seq(returnSeq)
                    .eye(targetEye)
                    .status(StageExecutionStatus.NOT_STARTED)
                    .rework(true)
                    .labDisposition(saved)
                    .ngQty(0)
                    .build();
            stageExecutionRepository.save(reworkRow);
        }

        // Transition back to IN_PROCESS
        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            Long orderId = job.getOrderItem().getRxOrder().getId();
            orderStateMachineService.transition(orderId, OrderStatusCode.IN_PROCESS, "Rework approved for stage: " + returnStage.getName(), labLeaderUserId);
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
        requireJobNumber(newJobNo);

        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();
        String reportEye = StageExecutionPolicy.normalizeEye(report.getEye(), StageExecutionPolicy.EYE_BOTH);
        String targetEye = StageExecutionPolicy.normalizeEye(eye, reportEye);

        // Widening a single-eye defect to BOTH (e.g. tint / AR colour matching) requires a reason.
        if (!StageExecutionPolicy.EYE_BOTH.equals(reportEye)
                && StageExecutionPolicy.EYE_BOTH.equals(targetEye)
                && (reason == null || reason.trim().isEmpty())) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Vui lòng nhập lý do khi chọn Remake cả 2 mắt (Both) để đồng màu");
        }

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        // Keep parentJob active when an untouched good eye still needs coating/QC2 (e.g. QC1 FAIL on 1 eye while the other is PASS_1).
        boolean keepParentActive = lenses.stream()
                .filter(l -> !StageExecutionPolicy.matchesEye(l, targetEye))
                .anyMatch(l -> StageExecutionPolicy.isActionableLens(l)
                        && l.getLensStatus() != LensStatus.PASS_2
                        && l.getLensStatus() != LensStatus.READY_TO_DELIVERY
                        && l.getLensStatus() != LensStatus.DELIVERED);

        if (newJobNo != null && !newJobNo.isBlank()) {
            java.util.Optional<ProductionJob> existingActive =
                    productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(newJobNo);
            if (existingActive.isPresent()) {
                boolean sameJob = existingActive.get().getId().equals(job.getId());
                if (keepParentActive || !sameJob) {
                    if (keepParentActive && sameJob) {
                        throw new AppException(ErrorCode.JOB_NUMBER_IN_USE,
                                "Mắt còn lại vẫn đang tiếp tục sản xuất trên JOB " + newJobNo + ", vui lòng nhập mã JOB khác cho tròng Remake");
                    }
                    throw new AppException(ErrorCode.JOB_NUMBER_IN_USE, newJobNo);
                }
            }
        }

        for (JobLens l : lenses) {
            if (StageExecutionPolicy.matchesEye(l, targetEye)) {
                l.setLensStatus(LensStatus.REMADE);
                jobLensRepository.save(l);
            }
        }

        if (keepParentActive) {
            job.setStatus(ProductionJobStatus.ACTIVE);
            job.setJobActive(true);
            productionJobRepository.save(job);

            // Narrow remaining NOT_STARTED stage executions on parentJob to the untouched good eye.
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

        // Create new Remake production job only for targetEye
        ProductionJob remakeJob = productionJobService.createRemakeJob(
                job.getId(), newJobNo, blankId, stageIds, targetEye, keepParentActive, labLeaderUserId);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REMAKE)
                .eye(targetEye)
                .remakeJob(remakeJob)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        // Transition order status to IN_PROCESS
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
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);
        requireItemNotCancelled(report);

        if (reason == null || reason.trim().length() < 20) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Lý do hủy phải có ít nhất 20 ký tự");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();
        // The eye of the report is kept on the decision; what stops is the whole item (Table 2.11).
        String targetEye = StageExecutionPolicy.normalizeEye(eye, report.getEye());
        List<ProductionJob> itemJobs = cancelItem(job);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.CANCELLED)
                .eye(targetEye)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);
        closeOtherOpenReports(itemJobs, report, labLeader);

        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            settleOrderAfterItemCancelled(job.getOrderItem().getRxOrder(), reason, labLeaderUserId);
        }

        return saved;
    }

    /**
     * UC-LL-08 step 3.3: production of the item stops for good. An item is one pair and a pair is never delivered as a
     * single eye (DR-13), so a defect of one eye also cancels the other one, including when a one-eye Remake left it on
     * the earlier JOB. Lenses scrapped by a Remake keep their own status. A stage in process is stopped; a stage nobody
     * started stays Not started (only a started run has a worker and a start time) and the closed JOB keeps it from
     * being started. Returns every JOB of the item.
     */
    private List<ProductionJob> cancelItem(ProductionJob failedJob) {
        Map<Long, ProductionJob> itemJobs = new LinkedHashMap<>();
        itemJobs.put(failedJob.getId(), failedJob);
        if (failedJob.getOrderItem() != null) {
            productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(failedJob.getOrderItem().getId())
                    .forEach(itemJob -> itemJobs.putIfAbsent(itemJob.getId(), itemJob));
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

    /**
     * A remake runs on the LensWare JOB number the Lab Leader records (GBR-LL-18, GBR-LL-26); IPOMS never makes one up.
     * Checked before anything is read or changed, so a refused decision leaves the report undecided.
     */
    private static void requireJobNumber(String jobNumber) {
        if (jobNumber == null || jobNumber.isBlank()) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("jobNumber", "The jobNumber field is required.")));
        }
    }

    /** A cancelled item is final (Table 2.11): no Rework, Remake or second Cancelled on any of its reports. */
    private void requireItemNotCancelled(DefectReport report) {
        OrderItem item = report.getProductionJob() == null ? null : report.getProductionJob().getOrderItem();
        if (item != null && CancelledOrderLine.isCancelled(
                jobLensRepository.findByProductionJobOrderItemId(item.getId()))) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
    }

    /** The other reports of the item still waiting for the Lab Leader are decided with it, so none stays in the queue. */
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

    /**
     * Table 2.7 / 2.11: no item left in production → Cancelled; every remaining item already packed → Ready to Delivery;
     * otherwise the order goes on with its other items and packing closes it later (UC-WK-05).
     */
    private void settleOrderAfterItemCancelled(RxOrder order, String reason, Long userId) {
        List<ProductionJob> orderJobs = productionJobRepository.findByRxOrderId(order.getId());
        List<ProductionJob> remaining = orderJobs.stream().filter(ProductionJob::isJobActive).toList();
        if (remaining.isEmpty()) {
            order.setCloseReason(reason);
            orderStateMachineService.transition(order.getId(), OrderStatusCode.CANCELLED, reason, userId);
            return;
        }
        List<Long> remainingItemIds = remaining.stream().map(job -> job.getOrderItem().getId()).toList();
        List<JobLens> remainingLenses = StageExecutionPolicy.effectiveLenses(orderJobs.stream()
                .filter(job -> remainingItemIds.contains(job.getOrderItem().getId()))
                .flatMap(job -> jobLensRepository.findByProductionJobId(job.getId()).stream())
                .toList());
        if (!remainingLenses.isEmpty()
                && remainingLenses.stream().allMatch(lens -> lens.getLensStatus() == LensStatus.READY_TO_DELIVERY)) {
            remaining.forEach(job -> job.setStatus(ProductionJobStatus.COMPLETED));
            productionJobRepository.saveAll(remaining);
            orderStateMachineService.transition(order.getId(), OrderStatusCode.READY_TO_DELIVERY,
                    "Item cancelled; the remaining items are ready for delivery", userId);
        }
    }

    private boolean eyeOverlaps(String execEye, String targetEye) {
        String a = StageExecutionPolicy.normalizeEye(execEye, StageExecutionPolicy.EYE_BOTH);
        String b = StageExecutionPolicy.normalizeEye(targetEye, StageExecutionPolicy.EYE_BOTH);
        return StageExecutionPolicy.EYE_BOTH.equals(a)
                || StageExecutionPolicy.EYE_BOTH.equals(b)
                || a.equals(b);
    }
}
