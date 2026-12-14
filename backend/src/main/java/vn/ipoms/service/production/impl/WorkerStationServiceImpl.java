package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.StationJobLookupResponse;
import vn.ipoms.dto.response.production.StationLensDetailResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStepRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.QcGatePolicy;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.WorkerStationService;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WorkerStationServiceImpl implements WorkerStationService {

    private final EmployeeRepository employeeRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final ProductionJobRepository productionJobRepository;
    private final PasswordEncoder passwordEncoder;
    private final OrderStateMachineService orderStateMachineService;
    private final ProductionStepRepository productionStepRepository;

    @Override
    @Transactional(readOnly = true)
    public Employee authenticateStationWorker(String employeeCode, String pin) {
        Employee employee = employeeRepository.findByEmployeeCode(employeeCode)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));

        if (employee.getPinHash() == null || !passwordEncoder.matches(pin, employee.getPinHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        return employee;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StageExecution> getStationQueue(Long stageId) {
        // Only open JOBs (a cancelled or replaced JOB keeps its Not started runs) and current runs: a run replaced by a newer one for its eye (Rework) is history, not work to do.
        Map<Long, List<StageExecution>> runsByJob = new HashMap<>();
        return stageExecutionRepository.findByStageIdAndStatus(stageId, StageExecutionStatus.NOT_STARTED).stream()
                .filter(exec -> exec.getProductionJob().isJobActive())
                .filter(exec -> StageExecutionPolicy.isCurrent(exec, runsByJob.computeIfAbsent(
                        exec.getProductionJob().getId(), stageExecutionRepository::findByProductionJobIdOrderBySeqAsc)))
                .toList();
    }

    @Override
    @Transactional
    public StageExecution scanStartStage(Long stageExecutionId, Long workerId) {
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        requireOpenJob(exec.getProductionJob());
        if (exec.getStatus() != StageExecutionStatus.NOT_STARTED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái chờ bắt đầu");
        }

        ProductionJob job = exec.getProductionJob();
        List<StageExecution> allRuns = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        if (!StageExecutionPolicy.isCurrent(exec, allRuns)) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
        List<StageExecution> jobExecutions = StageExecutionPolicy.latestBySeq(allRuns);

        if (exec.getSeq() != null && exec.getSeq() > 1) {
            // Prior stages of the same eye scope: a one-eye Rework of the other eye does not block or open this run.
            boolean hasUnfinishedPriorStage = jobExecutions.stream()
                    .anyMatch(e -> e.getSeq() != null && e.getSeq() < exec.getSeq()
                            && StageExecutionPolicy.eyesOverlap(e, exec)
                            && e.getStatus() != StageExecutionStatus.FINISHED);
            if (hasUnfinishedPriorStage) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn trước chưa hoàn thành, không thể bắt đầu công đoạn này");
            }
        }

        boolean hasOtherInProcess = jobExecutions.stream()
                .anyMatch(e -> !e.getId().equals(stageExecutionId) && e.getStatus() == StageExecutionStatus.IN_PROCESS);
        if (hasOtherInProcess) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Có công đoạn khác đang thực hiện, vui lòng hoàn thành trước khi bắt đầu công đoạn mới");
        }

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        List<JobLens> actionableLenses = lenses.stream()
                .filter(StageExecutionPolicy::isActionableLens)
                .toList();
        List<JobLens> targetLenses = actionableLenses.stream()
                .filter(l -> StageExecutionPolicy.matchesEye(l, exec.getEye()))
                .toList();
        if (targetLenses.isEmpty()) {
            targetLenses = actionableLenses.isEmpty() ? lenses : actionableLenses;
        }

        int stageNo = (exec.getStage() != null && exec.getStage().getStageNo() != null)
                ? exec.getStage().getStageNo() : 0;
        if (stageNo == 3) {
            boolean allPassedQc1 = targetLenses.stream().allMatch(l ->
                    l.getLensStatus() == LensStatus.PASS_1 ||
                    l.getLensStatus() == LensStatus.REWORK ||
                    l.getLensStatus() == LensStatus.PASS_2 ||
                    l.getLensStatus() == LensStatus.READY_TO_DELIVERY ||
                    l.getLensStatus() == LensStatus.DELIVERED);
            if (!allPassedQc1) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính chưa đạt kiểm định QC1 (PASS_1), không thể bắt đầu công đoạn Phủ cứng");
            }
        }

        // G5 (file 00 §3): Printing & Packing starts only after every lens passed QC2.
        if (stageNo == QcGatePolicy.PRINTING_PACKING_STAGE_NO
                && !targetLenses.stream().allMatch(l -> l.getLensStatus() == LensStatus.PASS_2
                        || l.getLensStatus() == LensStatus.READY_TO_DELIVERY
                        || l.getLensStatus() == LensStatus.DELIVERED)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính chưa đạt kiểm định QC2 (PASS_2), không thể bắt đầu công đoạn In & Đóng gói");
        }

        boolean isWaitingQc = targetLenses.stream().anyMatch(l ->
                l.getLensStatus() == LensStatus.WAITING_QC1 || l.getLensStatus() == LensStatus.WAITING_QC2);
        if (isWaitingQc) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đang chờ kiểm tra chất lượng (QC), không thể bắt đầu công đoạn mới");
        }

        boolean isErrorStatus = targetLenses.stream().anyMatch(l ->
                l.getLensStatus() == LensStatus.FAIL_1 ||
                l.getLensStatus() == LensStatus.FAIL_2 ||
                l.getLensStatus() == LensStatus.CANCELLED);
        if (isErrorStatus) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đang ở trạng thái lỗi hoặc chờ xử lý, không thể bắt đầu công đoạn mới");
        }

        Employee worker = resolveWorker(workerId);

        exec.setWorker(worker);
        exec.setStartedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.IN_PROCESS);

        StageExecution saved = stageExecutionRepository.save(exec);

        if (job.getOrderItem() != null && job.getOrderItem().getRxOrder() != null) {
            var rxOrder = job.getOrderItem().getRxOrder();
            if (rxOrder.getOrderStatus() != null
                    && OrderStatusCode.READY_FOR_PRODUCTION.name().equalsIgnoreCase(rxOrder.getOrderStatus().getCode())) {
                orderStateMachineService.transition(
                        rxOrder.getId(),
                        OrderStatusCode.IN_PROCESS,
                        "First stage started",
                        worker.getUser() != null ? worker.getUser().getId() : null
                );
            }
        }

        return saved;
    }

    /** UC-WK-02 step 11.1: a JOB closed by the Lab Leader (Cancelled, replaced by a Remake) takes no more scans. */
    private static void requireOpenJob(ProductionJob job) {
        if (!job.isJobActive()) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
    }

    /** The login id comes first; an employee without a web account is found by employee id. */
    private Employee resolveWorker(Long workerId) {
        return employeeRepository.findByUserId(workerId)
                .orElseGet(() -> employeeRepository.findById(workerId)
                        .orElseThrow(ResourceNotFoundException::new));
    }

    @Override
    @Transactional
    public StageExecution startJob(Long jobId, Long workerId) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));
        requireOpenJob(job);

        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId));

        Optional<StageExecution> inProcess = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst();
        if (inProcess.isPresent()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn '" +
                    (inProcess.get().getStage() != null ? inProcess.get().getStage().getName() : "") +
                    "' đang thực hiện, vui lòng hoàn thành trước khi bắt đầu công đoạn mới");
        }

        StageExecution nextStage = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.NOT_STARTED)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "Không có công đoạn nào đang chờ bắt đầu"));

        return scanStartStage(nextStage.getId(), workerId);
    }

    @Override
    @Transactional
    public StageExecution scanFinishStage(Long stageExecutionId, Long workerId) {
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        requireOpenJob(exec.getProductionJob());
        if (exec.getStatus() != StageExecutionStatus.IN_PROCESS) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái đang thực hiện");
        }
        // Only the current run of its eye is completed; a replaced run stays as history.
        if (!StageExecutionPolicy.isCurrent(exec,
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(exec.getProductionJob().getId()))) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
        // GBR-WK-01, UC-WK-02 step 11.2: only the worker who started the stage completes it (MSG-CM-23).
        if (exec.getWorker() != null && !exec.getWorker().getId().equals(resolveWorker(workerId).getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        exec.setCompletedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.FINISHED);
        exec.setNgQty(0);
        // The standard in force now is kept with the run: the flag and time-against-standard never follow later SC-18 edits.
        int standardMinutes = exec.getStage() != null
                ? productionStepRepository.sumTimedStandardMinutes(exec.getStage().getId()) : 0;
        exec.setStdMinutesApplied(standardMinutes);
        exec.setFlagged(StageExecutionPolicy.isFastFinish(exec.getStartedAt(), exec.getCompletedAt(), standardMinutes));

        StageExecution saved = stageExecutionRepository.save(exec);

        ProductionJob job = exec.getProductionJob();

        List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        boolean qc1Gate = QcGatePolicy.isQc1Gate(exec);
        boolean qc2Gate = !qc1Gate && QcGatePolicy.isQc2Gate(exec, latestExecs);
        if (qc1Gate || qc2Gate) {
            LensStatus waitingStatus = qc1Gate ? LensStatus.WAITING_QC1 : LensStatus.WAITING_QC2;
            for (JobLens lens : jobLensRepository.findByProductionJobId(job.getId())) {
                if (StageExecutionPolicy.isActionableLens(lens)
                        && StageExecutionPolicy.matchesEye(lens, exec.getEye())) {
                    lens.setLensStatus(waitingStatus);
                    jobLensRepository.save(lens);
                }
            }
        }

        return saved;
    }

    @Override
    @Transactional
    public StageExecution completeJob(Long jobId, Long workerId) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));
        requireOpenJob(job);

        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId));
        StageExecution current = executions.stream()
                .filter(e -> e.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST, "Không có công đoạn nào đang thực hiện"));

        return scanFinishStage(current.getId(), workerId);
    }

    @Override
    @Transactional
    public StageExecution holdJobStage(Long stageExecutionId, String stopReason, Long workerId) {
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        exec.setStatus(StageExecutionStatus.STOPPED);
        exec.setStopReason(stopReason);
        return stageExecutionRepository.save(exec);
    }

    @Override
    @Transactional
    public void markLensReadyToDelivery(Long jobLensId) {
        JobLens lens = jobLensRepository.findById(jobLensId)
                .orElseThrow(ResourceNotFoundException::new);
        if (lens.getLensStatus() != LensStatus.PASS_2 && lens.getLensStatus() != LensStatus.READY_TO_DELIVERY) {
            throw new AppException(ErrorCode.ORDER_NOT_READY, "Tròng kính phải đạt QC2 trước khi đóng gói");
        }

        lens.setLensStatus(LensStatus.READY_TO_DELIVERY);
        jobLensRepository.save(lens);

        Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
        List<ProductionJob> allOrderJobs = productionJobRepository.findByRxOrderId(orderId);
        List<ProductionJob> activeJobs = allOrderJobs.stream()
                .filter(ProductionJob::isJobActive).toList();
        List<JobLens> allOrderLenses = allOrderJobs.stream()
                .flatMap(j -> jobLensRepository.findByProductionJobId(j.getId()).stream())
                .toList();
        List<JobLens> effectiveLenses = StageExecutionPolicy.effectiveLenses(allOrderLenses);
        boolean allReady = !activeJobs.isEmpty() && !effectiveLenses.isEmpty()
                && effectiveLenses.stream().allMatch(item -> item.getLensStatus() == LensStatus.READY_TO_DELIVERY);
        if (allReady) {
            activeJobs.forEach(job -> job.setStatus(ProductionJobStatus.COMPLETED));
            orderStateMachineService.transition(orderId, OrderStatusCode.READY_TO_DELIVERY, "All lenses passed QC2 and ready for delivery", null);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public StationJobLookupResponse lookupByJobNo(String jobNo) {
        // A warranty rework may reuse the number of a finished job: the open job wins, else the newest one.
        ProductionJob job = productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(jobNo)
                .or(() -> productionJobRepository.findFirstByJobNoIgnoreCaseOrderByIdDesc(jobNo))
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Job not found with code: " + jobNo));

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        List<StationLensDetailResponse> lensResponses = lenses.stream()
                .map(StationLensDetailResponse::from)
                .toList();

        List<StageExecution> stages = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));

        return StationJobLookupResponse.from(job, lensResponses, stages);
    }
}
