package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.StageExecution;

import java.util.List;

public interface CoatingBatchService {

    /**
     * Create a new coating batch (HC or AR) with atomic code generation (UC-WK-02).
     */
    CoatingBatch createBatch(String stageCode, Long stageId, Long workerId);

    /**
     * Add a stage execution (lens) to the coating batch.
     */
    StageExecution addExecutionToBatch(Long batchId, Long stageExecutionId);

    /**
     * Complete the coating batch and finish all stage executions in this batch.
     */
    CoatingBatch completeBatch(Long batchId, Long workerId);

    /**
     * List open or completed batches (paged).
     */
    Page<CoatingBatch> listBatches(Pageable pageable);

    /**
     * Get executions inside a batch.
     */
    List<StageExecution> getBatchExecutions(Long batchId);
}
