package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.CoatingBatchRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.production.CoatingBatchService;
import vn.ipoms.service.production.WorkerStationService;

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
    private final WorkerStationService workerStationService;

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
        if (exec.getStage() == null || batch.getStage() == null
                || !exec.getStage().getId().equals(batch.getStage().getId())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn của JOB không khớp với công đoạn của mẻ phủ");
        }

        // Bắt đầu mẻ là bắt đầu tại trạm: áp dụng cùng cổng kiểm tra công đoạn trước, QC1/QC2 và trạng thái tròng (GBR-QC-03, GBR-QC-05).
        StageExecution started = workerStationService.scanStartStage(exec.getId(), workerRef(batch.getWorker()));
        started.setCoatingBatch(batch);
        started.setStartedAt(batch.getStartedAt());
        return stageExecutionRepository.save(started);
    }

    @Override
    @Transactional
    public CoatingBatch completeBatch(Long batchId, Long workerId) {
        CoatingBatch batch = coatingBatchRepository.findById(batchId)
                .orElseThrow(ResourceNotFoundException::new);

        if (batch.getCompletedAt() != null) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Coating batch is already completed");
        }
        // GBR-WK-01, UC-WK-02 bước 11.2: chỉ thợ đã bắt đầu mẻ mới được hoàn thành mẻ đó (MSG-CM-23).
        if (workerId != null) {
            Employee finisher = employeeRepository.findByUserId(workerId)
                    .orElseGet(() -> employeeRepository.findById(workerId)
                            .orElseThrow(ResourceNotFoundException::new));
            if (!finisher.getId().equals(batch.getWorker().getId())) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        batch.setCompletedAt(now);
        CoatingBatch savedBatch = coatingBatchRepository.save(batch);

        // Hoàn thành mẻ là hoàn thành tại trạm cho từng JOB, nên công đoạn phủ cuối tuyến sẽ đẩy sang chờ QC2.
        Long finisherId = workerId != null ? workerId : workerRef(batch.getWorker());
        // Chỉ hoàn thành các lượt chạy hiện tại; lượt chạy trong mẻ đã bị thay thế bởi Rework sẽ giữ nguyên.
        for (StageExecution exec : stageExecutionRepository.findByCoatingBatchId(batchId)) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS
                    && (exec.getProductionJob() == null || StageExecutionPolicy.isCurrent(exec,
                            stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(exec.getProductionJob().getId())))) {
                workerStationService.scanFinishStage(exec.getId(), finisherId);
            }
        }

        return savedBatch;
    }

    /** Các service tại trạm ưu tiên tìm thợ theo userId, nên truyền userId đăng nhập nếu nhân viên có tài khoản. */
    private static Long workerRef(Employee worker) {
        return worker.getUser() != null ? worker.getUser().getId() : worker.getId();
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
