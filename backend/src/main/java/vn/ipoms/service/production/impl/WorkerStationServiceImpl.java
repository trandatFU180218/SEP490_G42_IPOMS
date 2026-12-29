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
import vn.ipoms.service.production.validator.WorkerStationValidator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        // Chỉ lấy các JOB đang mở và lượt chạy hiện tại (tải theo lô theo jobIds để tránh lỗi N+1).
        List<StageExecution> candidates = stageExecutionRepository.findByStageIdAndStatus(
                stageId, StageExecutionStatus.NOT_STARTED);
        Set<Long> activeJobIds = new LinkedHashSet<>();
        for (StageExecution exec : candidates) {
            if (exec.getProductionJob().isJobActive()) {
                activeJobIds.add(exec.getProductionJob().getId());
            }
        }
        if (activeJobIds.isEmpty()) {
            return List.of();
        }

        Map<Long, List<StageExecution>> runsByJob = new HashMap<>();
        for (StageExecution run : stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(activeJobIds)) {
            runsByJob.computeIfAbsent(run.getProductionJob().getId(), k -> new ArrayList<>()).add(run);
        }

        List<StageExecution> queue = new ArrayList<>();
        for (StageExecution exec : candidates) {
            if (!exec.getProductionJob().isJobActive()) {
                continue;
            }
            List<StageExecution> jobRuns = runsByJob.getOrDefault(exec.getProductionJob().getId(), List.of());
            if (StageExecutionPolicy.isCurrent(exec, jobRuns)) {
                queue.add(exec);
            }
        }
        return queue;
    }

    @Override
    @Transactional
    public StageExecution scanStartStage(Long stageExecutionId, Long workerId) {
        // 1. Tải dữ liệu & kiểm tra điều kiện hợp lệ
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionJob job = exec.getProductionJob();
        List<StageExecution> allRuns = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        WorkerStationValidator.requireStartable(exec, allRuns, lenses);

        // 2. Thực thi: gán thợ, bắt đầu công đoạn, chuyển trạng thái đơn READY_FOR_PRODUCTION -> IN_PROCESS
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

    @Override
    @Transactional
    public StageExecution startJob(Long jobId, Long workerId) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));
        WorkerStationValidator.requireOpenJob(job);

        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId));

        StageExecution nextStage = null;
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                String stageName = exec.getStage() != null ? exec.getStage().getName() : "";
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Công đoạn '" + stageName + "' đang thực hiện, vui lòng hoàn thành trước khi bắt đầu công đoạn mới");
            }
            if (nextStage == null && exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                nextStage = exec;
            }
        }
        if (nextStage == null) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Không có công đoạn nào đang chờ bắt đầu");
        }
        return scanStartStage(nextStage.getId(), workerId);
    }

    @Override
    @Transactional
    public StageExecution scanFinishStage(Long stageExecutionId, Long workerId) {
        // 1. Tải dữ liệu & kiểm tra điều kiện hợp lệ (tải allRuns một lần để dùng lại cho bước kiểm tra cổng QC2)
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);
        ProductionJob job = exec.getProductionJob();
        List<StageExecution> allRuns = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
        Employee actor = exec.getWorker() != null ? resolveWorker(workerId) : null;
        WorkerStationValidator.requireFinishable(exec, allRuns, actor);

        // 2. Thực thi: hoàn thành công đoạn, lưu thời gian chuẩn & cờ làm nhanh, cập nhật trạng thái cổng QC
        exec.setCompletedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.FINISHED);
        exec.setNgQty(0);
        int standardMinutes = exec.getStage() != null
                ? productionStepRepository.sumTimedStandardMinutes(exec.getStage().getId()) : 0;
        exec.setStdMinutesApplied(standardMinutes);
        exec.setFlagged(StageExecutionPolicy.isFastFinish(exec.getStartedAt(), exec.getCompletedAt(), standardMinutes));
        StageExecution saved = stageExecutionRepository.save(exec);

        List<StageExecution> latestExecs = StageExecutionPolicy.latestBySeq(allRuns);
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
        WorkerStationValidator.requireOpenJob(job);

        List<StageExecution> executions = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId));
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                return scanFinishStage(exec.getId(), workerId);
            }
        }
        throw new AppException(ErrorCode.BAD_REQUEST, "Không có công đoạn nào đang thực hiện");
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
        List<ProductionJob> activeJobs = new ArrayList<>();
        List<Long> jobIds = new ArrayList<>(allOrderJobs.size());
        for (ProductionJob j : allOrderJobs) {
            jobIds.add(j.getId());
            if (j.isJobActive()) {
                activeJobs.add(j);
            }
        }
        if (activeJobs.isEmpty()) {
            return;
        }

        List<JobLens> allOrderLenses = jobLensRepository.findByProductionJobIdIn(jobIds);
        List<JobLens> effectiveLenses = StageExecutionPolicy.effectiveLenses(allOrderLenses);
        if (effectiveLenses.isEmpty()) {
            return;
        }
        for (JobLens item : effectiveLenses) {
            if (item.getLensStatus() != LensStatus.READY_TO_DELIVERY) {
                return;
            }
        }
        for (ProductionJob activeJob : activeJobs) {
            activeJob.setStatus(ProductionJobStatus.COMPLETED);
        }
        orderStateMachineService.transition(
                orderId, OrderStatusCode.READY_TO_DELIVERY, "All lenses passed QC2 and ready for delivery", null);
    }

    @Override
    @Transactional(readOnly = true)
    public StationJobLookupResponse lookupByJobNo(String jobNo) {
        // Rework bảo hành có thể dùng lại số của JOB đã hoàn thành: ưu tiên JOB đang mở, nếu không có thì lấy JOB mới nhất.
        ProductionJob job = productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(jobNo)
                .or(() -> productionJobRepository.findFirstByJobNoIgnoreCaseOrderByIdDesc(jobNo))
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Job not found with code: " + jobNo));

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        List<StationLensDetailResponse> lensResponses = new ArrayList<>(lenses.size());
        for (JobLens lens : lenses) {
            lensResponses.add(StationLensDetailResponse.from(lens));
        }

        List<StageExecution> stages = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));

        return StationJobLookupResponse.from(job, lensResponses, stages);
    }

    /** Ưu tiên tìm theo userId đăng nhập; nếu nhân viên không có tài khoản web thì tìm theo employeeId. */
    private Employee resolveWorker(Long workerId) {
        return employeeRepository.findByUserId(workerId)
                .orElseGet(() -> employeeRepository.findById(workerId)
                        .orElseThrow(ResourceNotFoundException::new));
    }
}
