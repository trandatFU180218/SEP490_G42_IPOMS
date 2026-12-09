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
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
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
import vn.ipoms.service.quality.LabDispositionService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LabDispositionServiceImpl implements LabDispositionService {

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
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionStage returnStage = productionStageRepository.findById(returnStageId)
                .orElseThrow(ResourceNotFoundException::new);

        if (returnStage.getStageNo() == null || (returnStage.getStageNo() != 2 && returnStage.getStageNo() != 3)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Chỉ cho phép Rework về công đoạn 2 (Surface) hoặc công đoạn 3 (Hard Coat)");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();

        // Check if AR-Coated lens (Stage 4) already finished
        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        boolean arCoatFinished = executions.stream().anyMatch(e ->
                e.getStage() != null && e.getStage().getStageNo() != null && e.getStage().getStageNo() == 4
                        && e.getStatus() == StageExecutionStatus.FINISHED
        );
        if (arCoatFinished) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đã qua phủ phản quang (AR Coat), không thể Rework mà phải làm lại (Remake) hoặc từ chối");
        }

        // 1. Activate Job
        job.setStatus(ProductionJobStatus.ACTIVE);
        productionJobRepository.save(job);

        // 2. Set all JobLens to REWORK
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        for (JobLens l : lenses) {
            l.setLensStatus(LensStatus.REWORK);
            jobLensRepository.save(l);
        }

        // 3. Configure stage executions
        StageExecution returnExec = executions.stream()
                .filter(e -> e.getStage() != null && e.getStage().getId().equals(returnStageId))
                .findFirst()
                .orElse(null);

        int returnSeq = returnExec != null ? returnExec.getSeq() : returnStage.getStageNo();

        // Remove any duplicate stage executions for this job
        java.util.Set<Integer> seenSeqs = new java.util.HashSet<>();
        List<StageExecution> toDelete = new java.util.ArrayList<>();
        for (StageExecution e : executions) {
            if (!seenSeqs.add(e.getSeq())) {
                toDelete.add(e);
            }
        }
        if (!toDelete.isEmpty()) {
            stageExecutionRepository.deleteAll(toDelete);
            executions.removeAll(toDelete);
        }

        // Reset stages from returnSeq onwards
        for (StageExecution exec : executions) {
            if (exec.getSeq() == returnSeq) {
                exec.setStatus(StageExecutionStatus.NOT_STARTED);
                exec.setRework(true);
                exec.setNgQty(0);
                exec.setWorker(null);
                exec.setStartedAt(null);
                exec.setCompletedAt(null);
                exec.setStopReason(null);
                stageExecutionRepository.save(exec);
            } else if (exec.getSeq() > returnSeq) {
                // A later stage already worked on this lens is done again too: its next run is Rework, not original
                // output (statistics, WorkerOutputRules). A stage never reached keeps its first run as original work.
                if (exec.getStatus() != StageExecutionStatus.NOT_STARTED) {
                    exec.setRework(true);
                }
                exec.setStatus(StageExecutionStatus.NOT_STARTED);
                exec.setWorker(null);
                exec.setStartedAt(null);
                exec.setCompletedAt(null);
                exec.setStopReason(null);
                stageExecutionRepository.save(exec);
            }
        }

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REWORK)
                .returnStage(returnStage)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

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
        return executeRemake(defectReportId, newJobNo, null, null, reason, labLeaderUserId);
    }

    @Override
    @Transactional
    public LabDisposition executeRemake(Long defectReportId, String newJobNo, Long blankId, List<Long> stageIds, String reason, Long labLeaderUserId) {
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();

        if (newJobNo != null && !newJobNo.isBlank()) {
            java.util.Optional<ProductionJob> existingActive =
                    productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(newJobNo);
            if (existingActive.isPresent() &&!existingActive.get().getId().equals(job.getId())) {
                throw new AppException(ErrorCode.JOB_NUMBER_IN_USE, newJobNo);
            }
        }

        String eye = report.getEye();
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        for (JobLens l : lenses) {
            boolean match = "BOTH".equalsIgnoreCase(eye)
                    || (l.getOrderEye() != null && l.getOrderEye().getSide() != null
                        && l.getOrderEye().getSide().name().equalsIgnoreCase(eye));
            if (match) {
                l.setLensStatus(LensStatus.REMADE);
                jobLensRepository.save(l);
            }
        }

        // Create new Remake production job
        ProductionJob remakeJob = productionJobService.createRemakeJob(job.getId(), newJobNo, blankId, stageIds, labLeaderUserId);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REMAKE)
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
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        if (reason == null || reason.trim().length() < 20) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Lý do hủy phải có ít nhất 20 ký tự");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionJob job = report.getProductionJob();
        job.setStatus(ProductionJobStatus.STOPPED);
        productionJobRepository.save(job);

        String eye = report.getEye();
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        for (JobLens l : lenses) {
            boolean match = "BOTH".equalsIgnoreCase(eye)
                    || (l.getOrderEye() != null && l.getOrderEye().getSide() != null
                        && l.getOrderEye().getSide().name().equalsIgnoreCase(eye));
            if (match) {
                l.setLensStatus(LensStatus.CANCELLED);
                jobLensRepository.save(l);
            }
        }
        if (!lenses.isEmpty() && lenses.stream().allMatch(lens -> lens.getLensStatus() == LensStatus.CANCELLED)) {
            job.setJobActive(false);
        }

        List<StageExecution> execs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        for (StageExecution exec : execs) {
            if (exec.getStatus() == StageExecutionStatus.NOT_STARTED
                    || exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                exec.setStatus(StageExecutionStatus.STOPPED);
                exec.setStopReason("DEFECT_CANCELLED");
                exec.setCompletedAt(LocalDateTime.now());
                stageExecutionRepository.save(exec);
            }
        }

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.CANCELLED)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            var order = job.getOrderItem().getRxOrder();
            boolean hasRemainingItems = job.isJobActive() || productionJobRepository.findByRxOrderId(order.getId())
                    .stream().anyMatch(ProductionJob::isJobActive);
            if (!hasRemainingItems) {
                order.setCloseReason(reason);
                orderStateMachineService.transition(order.getId(), OrderStatusCode.CANCELLED, reason, labLeaderUserId);
            }
        }

        return saved;
    }
}
