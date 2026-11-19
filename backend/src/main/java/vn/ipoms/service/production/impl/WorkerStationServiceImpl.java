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
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.WorkerStationService;

import java.time.LocalDateTime;
import java.util.List;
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
        return stageExecutionRepository.findByStageIdAndStatus(stageId, StageExecutionStatus.NOT_STARTED);
    }

    @Override
    @Transactional
    public StageExecution scanStartStage(Long stageExecutionId, Long workerId) {
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        if (exec.getStatus() != StageExecutionStatus.NOT_STARTED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái chờ bắt đầu");
        }

        ProductionJob job = exec.getProductionJob();
        List<StageExecution> jobExecutions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());

        // G1: Tuần tự công đoạn (Sequential execution)
        if (exec.getSeq() != null && exec.getSeq() > 1) {
            boolean hasUnfinishedPriorStage = jobExecutions.stream()
                    .anyMatch(e -> e.getSeq() != null && e.getSeq() < exec.getSeq()
                            && e.getStatus() != StageExecutionStatus.FINISHED);
            if (hasUnfinishedPriorStage) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn trước chưa hoàn thành, không thể bắt đầu công đoạn này");
            }
        }

        // Kiểm tra xem có công đoạn nào khác của JOB đang thực hiện không
        boolean hasOtherInProcess = jobExecutions.stream()
                .anyMatch(e -> !e.getId().equals(stageExecutionId) && e.getStatus() == StageExecutionStatus.IN_PROCESS);
        if (hasOtherInProcess) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Có công đoạn khác đang thực hiện, vui lòng hoàn thành trước khi bắt đầu công đoạn mới");
        }

        // Chặn theo trạng thái của tròng: không ở trạng thái chờ QC hoặc lỗi
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());

        // G3: Cổng kiểm tra QC1 trước khi vào công đoạn Phủ cứng (stageNo == 3)
        int stageNo = (exec.getStage() != null && exec.getStage().getStageNo() != null)
                ? exec.getStage().getStageNo() : 0;
        if (stageNo == 3) {
            boolean allPassedQc1 = lenses.stream().allMatch(l ->
                    l.getLensStatus() == LensStatus.PASS_1 ||
                    l.getLensStatus() == LensStatus.REWORK ||
                    l.getLensStatus() == LensStatus.PASS_2 ||
                    l.getLensStatus() == LensStatus.READY_TO_DELIVERY ||
                    l.getLensStatus() == LensStatus.DELIVERED);
            if (!allPassedQc1) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính chưa đạt kiểm định QC1 (PASS_1), không thể bắt đầu công đoạn Phủ cứng");
            }
        }

        // Cổng kiểm tra QC2 trước khi vào công đoạn In dấu & Đóng gói (stageNo == 5)
        if (stageNo == 5) {
            boolean allPassedQc2 = lenses.stream().allMatch(l ->
                    l.getLensStatus() == LensStatus.PASS_2 ||
                    l.getLensStatus() == LensStatus.READY_TO_DELIVERY ||
                    l.getLensStatus() == LensStatus.DELIVERED);
            if (!allPassedQc2) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính chưa đạt kiểm định QC2 (PASS_2), không thể bắt đầu công đoạn In dấu & Đóng gói");
            }
        }

        boolean isWaitingQc = lenses.stream().anyMatch(l ->
                l.getLensStatus() == LensStatus.WAITING_QC1 || l.getLensStatus() == LensStatus.WAITING_QC2);
        if (isWaitingQc) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đang chờ kiểm tra chất lượng (QC), không thể bắt đầu công đoạn mới");
        }

        boolean isErrorStatus = lenses.stream().anyMatch(l ->
                l.getLensStatus() == LensStatus.FAIL_1 ||
                l.getLensStatus() == LensStatus.FAIL_2 ||
                l.getLensStatus() == LensStatus.WAITING_DISPOSITION ||
                l.getLensStatus() == LensStatus.CANCELLED);
        if (isErrorStatus) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Tròng kính đang ở trạng thái lỗi hoặc chờ xử lý, không thể bắt đầu công đoạn mới");
        }

        Employee worker = employeeRepository.findByUserId(workerId)
                .orElseGet(() -> employeeRepository.findById(workerId)
                        .orElseThrow(ResourceNotFoundException::new));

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

        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);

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

        if (exec.getStatus() != StageExecutionStatus.IN_PROCESS) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái đang thực hiện");
        }

        exec.setCompletedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.FINISHED);
        exec.setNgQty(0);

        StageExecution saved = stageExecutionRepository.save(exec);

        ProductionJob job = exec.getProductionJob();
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());

        int stageNo = (exec.getStage() != null && exec.getStage().getStageNo() != null)
                ? exec.getStage().getStageNo() : 0;
        if (stageNo == 2) {
            for (JobLens l : lenses) {
                l.setLensStatus(LensStatus.WAITING_QC1);
                jobLensRepository.save(l);
            }
        } else if (stageNo == 4) {
            for (JobLens l : lenses) {
                l.setLensStatus(LensStatus.WAITING_QC2);
                jobLensRepository.save(l);
            }
        } else if (stageNo == 5) {
            job.setStatus(ProductionJobStatus.COMPLETED);
            productionJobRepository.save(job);
        }

        return saved;
    }

    @Override
    @Transactional
    public StageExecution completeJob(Long jobId, Long workerId) {
        ProductionJob job = productionJobRepository.findById(jobId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy JOB: " + jobId));

        List<StageExecution> executions = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(jobId);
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

        lens.setLensStatus(LensStatus.READY_TO_DELIVERY);
        jobLensRepository.save(lens);

        // Check if all lenses of this production job are ready to delivery
        List<JobLens> lenses = jobLensRepository.findByProductionJobId(lens.getProductionJob().getId());
        boolean allReady = lenses.stream().allMatch(l -> l.getLensStatus() == LensStatus.READY_TO_DELIVERY);

        if (allReady) {
            Long orderId = lens.getProductionJob().getOrderItem().getRxOrder().getId();
            orderStateMachineService.transition(orderId, OrderStatusCode.READY_TO_DELIVERY, "All lenses passed QC2 and ready for delivery", null);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public StationJobLookupResponse lookupByJobNo(String jobNo) {
        ProductionJob job = productionJobRepository.findByJobNo(jobNo)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Job not found with code: " + jobNo));

        List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
        List<StationLensDetailResponse> lensResponses = lenses.stream()
                .map(StationLensDetailResponse::from)
                .toList();

        List<StageExecution> stages = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());

        return StationJobLookupResponse.from(job, lensResponses, stages);
    }
}
