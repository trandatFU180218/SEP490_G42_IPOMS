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
            throw new AppException(ErrorCode.BAD_REQUEST, "Stage execution is already in process or finished");
        }

        Employee worker = employeeRepository.findByUserId(workerId)
                .orElseGet(() -> employeeRepository.findById(workerId)
                        .orElseThrow(ResourceNotFoundException::new));

        exec.setWorker(worker);
        exec.setStartedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.IN_PROCESS);

        return stageExecutionRepository.save(exec);
    }

    @Override
    @Transactional
    public StageExecution scanFinishStage(Long stageExecutionId, Long workerId) {
        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        if (exec.getStatus() != StageExecutionStatus.IN_PROCESS) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Stage execution is not in process");
        }

        exec.setCompletedAt(LocalDateTime.now());
        exec.setStatus(StageExecutionStatus.FINISHED);

        StageExecution saved = stageExecutionRepository.save(exec);

        // If this is stage 8 (Packing), automatically complete job, mark lenses ready and transition order
        if (exec.getStage() != null && exec.getStage().getStageNo() == 8) {
            ProductionJob job = exec.getProductionJob();
            job.setStatus(ProductionJobStatus.COMPLETED);
            productionJobRepository.save(job);

            List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
            for (JobLens l : lenses) {
                l.setLensStatus(LensStatus.READY_TO_DELIVERY);
                jobLensRepository.save(l);
            }
            Long orderId = job.getOrderItem().getRxOrder().getId();
            orderStateMachineService.transition(orderId, OrderStatusCode.READY_TO_DELIVERY, "Completed Stage 8 (Packing)", null);
        }

        return saved;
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
