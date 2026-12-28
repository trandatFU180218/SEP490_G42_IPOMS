package vn.ipoms.repository.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.quality.QcInspection;

import java.util.Collection;
import java.util.List;

public interface QcInspectionRepository extends JpaRepository<QcInspection, Long> {

    @EntityGraph(attributePaths = {"jobLens.orderEye", "inspectedBy"})
    List<QcInspection> findByJobLensIdOrderByInspectedAtDesc(Long jobLensId);

    @EntityGraph(attributePaths = {"jobLens.orderEye", "inspectedBy"})
    List<QcInspection> findByJobLensIdInOrderByInspectedAtDesc(Collection<Long> jobLensIds);

    @EntityGraph(attributePaths = {"jobLens.orderEye", "inspectedBy"})
    Page<QcInspection> findByCheckpointAndResult(QcCheckpoint checkpoint, QcResult result, Pageable pageable);
}
