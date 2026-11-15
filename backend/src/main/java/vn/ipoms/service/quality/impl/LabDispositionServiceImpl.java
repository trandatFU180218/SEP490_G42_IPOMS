package vn.ipoms.service.quality.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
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
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.quality.LabDispositionService;

@Service
@RequiredArgsConstructor
public class LabDispositionServiceImpl implements LabDispositionService {

    private final LabDispositionRepository labDispositionRepository;
    private final DefectReportRepository defectReportRepository;
    private final ProductionStageRepository productionStageRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final UserRepository userRepository;
    private final ProductionJobService productionJobService;
    private final OrderStateMachineService orderStateMachineService;

    @Override
    @Transactional
    public LabDisposition executeRework(Long defectReportId, Long returnStageId, String reason, Long labLeaderUserId) {
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        ProductionStage returnStage = productionStageRepository.findById(returnStageId)
                .orElseThrow(ResourceNotFoundException::new);

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        JobLens lens = report.getJobLens();
        lens.setLensStatus(LensStatus.REWORK);
        jobLensRepository.save(lens);

        // Add a rework StageExecution record
        StageExecution reworkExec = StageExecution.builder()
                .productionJob(lens.getProductionJob())
                .stage(returnStage)
                .seq(returnStage.getStageNo())
                .rework(true)
                .status(StageExecutionStatus.NOT_STARTED)
                .build();
        stageExecutionRepository.save(reworkExec);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REWORK)
                .returnStage(returnStage)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        // Transition back to IN_PROCESS
        Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.IN_PROCESS, "Rework approved for stage: " + returnStage.getName(), labLeaderUserId);

        return saved;
    }

    @Override
    @Transactional
    public LabDisposition executeRemake(Long defectReportId, String newJobNo, String reason, Long labLeaderUserId) {
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        JobLens oldLens = report.getJobLens();
        oldLens.setLensStatus(LensStatus.REMADE);
        jobLensRepository.save(oldLens);

        // Create new Remake production job
        ProductionJob remakeJob = productionJobService.createRemakeJob(oldLens.getProductionJob().getId(), newJobNo, labLeaderUserId);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REMAKE)
                .remakeJob(remakeJob)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        // Transition order status to IN_PROCESS
        Long orderId = oldLens.getProductionJob().getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.IN_PROCESS, "Remake job created: " + newJobNo, labLeaderUserId);

        return saved;
    }

    @Override
    @Transactional
    public LabDisposition executeReject(Long defectReportId, String reason, Long labLeaderUserId) {
        DefectReport report = defectReportRepository.findById(defectReportId)
                .orElseThrow(ResourceNotFoundException::new);

        if (reason == null || reason.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Reason is required for rejection");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        JobLens lens = report.getJobLens();
        lens.setLensStatus(LensStatus.REJECTED);
        jobLensRepository.save(lens);

        LabDisposition disposition = LabDisposition.builder()
                .defectReport(report)
                .decision(DispositionDecision.REJECTED)
                .reason(reason)
                .decidedBy(labLeader)
                .build();

        LabDisposition saved = labDispositionRepository.save(disposition);

        Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
        orderStateMachineService.transition(orderId, OrderStatusCode.REJECTED, reason, labLeaderUserId);

        return saved;
    }
}
