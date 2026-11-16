package vn.ipoms.repository.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.production.CoatingBatch;

import java.util.List;
import java.util.Optional;

public interface CoatingBatchRepository extends JpaRepository<CoatingBatch, Long> {

    @EntityGraph(attributePaths = {"stage", "worker"})
    Optional<CoatingBatch> findByBatchCode(String batchCode);

    @EntityGraph(attributePaths = {"stage", "worker"})
    List<CoatingBatch> findByStageIdAndCompletedAtIsNull(Long stageId);

    @EntityGraph(attributePaths = {"stage", "worker"})
    Page<CoatingBatch> findAll(Pageable pageable);
}
