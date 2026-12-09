package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;

import java.util.List;
import java.util.Optional;

public interface StageExecutionRepository extends JpaRepository<StageExecution, Long> {

    @EntityGraph(attributePaths = {"stage", "worker", "coatingBatch", "labDisposition"})
    List<StageExecution> findByProductionJobIdOrderBySeqAsc(Long productionJobId);

    @EntityGraph(attributePaths = {"stage", "worker", "coatingBatch", "labDisposition"})
    List<StageExecution> findByProductionJobIdOrderBySeqAscIdAsc(Long productionJobId);

    @EntityGraph(attributePaths = {"stage"})
    List<StageExecution> findByProductionJobIdInOrderBySeqAscIdAsc(List<Long> jobIds);

    @EntityGraph(attributePaths = {"stage", "worker", "coatingBatch", "labDisposition"})
    Optional<StageExecution> findFirstByProductionJobIdAndSeqOrderByIdDesc(Long productionJobId, Integer seq);

    @EntityGraph(attributePaths = {"stage", "worker"})
    List<StageExecution> findByCoatingBatchId(Long coatingBatchId);

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "stage"})
    List<StageExecution> findByWorkerIdAndStatus(Long workerId, StageExecutionStatus status);

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "stage"})
    List<StageExecution> findByStageIdAndStatus(Long stageId, StageExecutionStatus status);

    @EntityGraph(attributePaths = {"stage", "worker"})
    List<StageExecution> findByCompletedAtGreaterThanEqualAndCompletedAtLessThan(
            java.time.LocalDateTime start, java.time.LocalDateTime end);
}
