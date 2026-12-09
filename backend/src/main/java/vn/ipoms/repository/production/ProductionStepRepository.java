package vn.ipoms.repository.production;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.production.ProductionStep;

import java.util.List;

public interface ProductionStepRepository extends JpaRepository<ProductionStep, Long> {

    List<ProductionStep> findByStageIdOrderBySeqAsc(Long stageId);

    List<ProductionStep> findAllByOrderByStageIdAscSeqAsc();

    /**
     * Standard minutes measured between a worker's Start and Complete of the stage: the active steps of SC-18, QC steps
     * excluded (QC is recorded apart from the worker's run). 0 when no step has standard minutes.
     */
    @Query("SELECT COALESCE(SUM(s.stdMinutes), 0) FROM ProductionStep s "
            + "WHERE s.stage.id = :stageId AND s.active = true AND s.qcStep = false")
    int sumTimedStandardMinutes(@Param("stageId") Long stageId);

    boolean existsByStageIdAndNameIgnoreCase(Long stageId, String name);
    boolean existsByStageIdAndNameIgnoreCaseAndIdNot(Long stageId, String name, Long id);
}
