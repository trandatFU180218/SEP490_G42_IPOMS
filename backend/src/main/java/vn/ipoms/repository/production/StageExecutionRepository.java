package vn.ipoms.repository.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StageExecutionRepository extends JpaRepository<StageExecution, Long> {

    @EntityGraph(attributePaths = {"stage", "worker", "coatingBatch", "labDisposition"})
    List<StageExecution> findByProductionJobIdOrderBySeqAsc(Long productionJobId);

    @EntityGraph(attributePaths = {"stage", "worker", "coatingBatch", "labDisposition"})
    List<StageExecution> findByProductionJobIdOrderBySeqAscIdAsc(Long productionJobId);

    @EntityGraph(attributePaths = {"stage"})
    List<StageExecution> findByProductionJobIdInOrderBySeqAscIdAsc(List<Long> jobIds);

    @EntityGraph(attributePaths = {"stage", "worker", "labDisposition"})
    List<StageExecution> findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(Collection<Long> jobIds);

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
            LocalDateTime start, LocalDateTime end);

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "stage", "worker"})
    @Query("""
            select e from StageExecution e
            where e.status in (vn.ipoms.entity.enums.StageExecutionStatus.FINISHED,
                               vn.ipoms.entity.enums.StageExecutionStatus.STOPPED)
              and (:jobId is null or e.productionJob.id = :jobId)
              and (:employeeId is null or e.worker.id = :employeeId)
              and (:fastOnly = false
                   or (e.status = vn.ipoms.entity.enums.StageExecutionStatus.FINISHED and e.flagged = true))
              and (:fromStart is null or e.completedAt is null or e.completedAt >= :fromStart)
              and (:toExclusive is null or e.completedAt is null or e.completedAt < :toExclusive)
            order by coalesce(e.completedAt, e.startedAt) desc, e.id desc
            """)
    Page<StageExecution> searchProcessLogs(
            @Param("fastOnly") boolean fastOnly,
            @Param("employeeId") Long employeeId,
            @Param("jobId") Long jobId,
            @Param("fromStart") LocalDateTime fromStart,
            @Param("toExclusive") LocalDateTime toExclusive,
            Pageable pageable);
}
