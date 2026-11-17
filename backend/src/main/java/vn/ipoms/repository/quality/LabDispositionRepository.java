package vn.ipoms.repository.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.quality.LabDisposition;

import java.util.Optional;

public interface LabDispositionRepository extends JpaRepository<LabDisposition, Long> {

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Optional<LabDisposition> findByDefectReportId(Long defectReportId);

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Optional<LabDisposition> findByRemakeJobId(Long remakeJobId);

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Page<LabDisposition> findByDecision(DispositionDecision decision, Pageable pageable);
}
