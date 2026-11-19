package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.CoatingBatchRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.production.CoatingBatchService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CoatingBatchServiceImpl implements CoatingBatchService {

    private final CoatingBatchRepository coatingBatchRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;
    private final EmployeeRepository employeeRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final JobLensRepository jobLensRepository;

    @Override
    @Transactional
    public CoatingBatch createBatch(String stageCode, Long stageId, Long workerId) {
        ProductionStage stage = productionStageRepository.findById(stageId)
                .orElseThrow(ResourceNotFoundException::new);

        Employee worker = employeeRepository.findById(workerId)
                .orElseThrow(ResourceNotFoundException::new);

        String batchCode = codeGeneratorService.generateCoatingBatchCode(stageCode);

        CoatingBatch batch = CoatingBatch.builder()
                .batchCode(batchCode)
                .stage(stage)
                .worker(worker)
                .startedAt(LocalDateTime.now())
                .build();

        return coatingBatchRepository.save(batch);
    }

    @Override
    @Transactional
    public StageExecution addExecutionToBatch(Long batchId, Long stageExecutionId) {
        CoatingBatch batch = coatingBatchRepository.findById(batchId)
                .orElseThrow(ResourceNotFoundException::new);

        StageExecution exec = stageExecutionRepository.findById(stageExecutionId)
                .orElseThrow(ResourceNotFoundException::new);

        if (batch.getCompletedAt() != null) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Cannot add to a completed coating batch");
        }

        exec.setCoatingBatch(batch);
        exec.setWorker(batch.getWorker());
        exec.setStartedAt(batch.getStartedAt());
        exec.setStatus(StageExecutionStatus.IN_PROCESS);

        return stageExecutionRepository.save(exec);
    }

    @Override
    @Transactional
    public CoatingBatch completeBatch(Long batchId, Long workerId) {
        CoatingBatch batch = coatingBatchRepository.findById(batchId)
                .orElseThrow(ResourceNotFoundException::new);

        if (batch.getCompletedAt() != null) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Coating batch is already completed");
        }

        LocalDateTime now = LocalDateTime.now();
        batch.setCompletedAt(now);
        CoatingBatch savedBatch = coatingBatchRepository.save(batch);

        // Mark all executions in this batch as finished
        List<StageExecution> executions = stageExecutionRepository.findByCoatingBatchId(batchId);
        boolean isStage4 = batch.getStage() != null && batch.getStage().getStageNo() != null && batch.getStage().getStageNo() == 4;
        for (StageExecution exec : executions) {
            exec.setStatus(StageExecutionStatus.FINISHED);
            exec.setCompletedAt(now);
            stageExecutionRepository.save(exec);

            if (isStage4 && exec.getProductionJob() != null) {
                List<JobLens> lenses = jobLensRepository.findByProductionJobId(exec.getProductionJob().getId());
                for (JobLens l : lenses) {
                    l.setLensStatus(LensStatus.WAITING_QC2);
                    jobLensRepository.save(l);
                }
            }
        }

        return savedBatch;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CoatingBatch> listBatches(Pageable pageable) {
        return coatingBatchRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StageExecution> getBatchExecutions(Long batchId) {
        return stageExecutionRepository.findByCoatingBatchId(batchId);
    }
}
