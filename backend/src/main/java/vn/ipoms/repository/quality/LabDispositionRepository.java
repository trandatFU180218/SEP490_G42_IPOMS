package vn.ipoms.repository.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.quality.LabDisposition;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LabDispositionRepository extends JpaRepository<LabDisposition, Long> {

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Optional<LabDisposition> findByDefectReportId(Long defectReportId);

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    List<LabDisposition> findByDefectReportIdIn(Collection<Long> defectReportIds);

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Optional<LabDisposition> findByRemakeJobId(Long remakeJobId);

    @EntityGraph(attributePaths = {"defectReport.productionJob", "returnStage", "remakeJob", "decidedBy"})
    Page<LabDisposition> findByDecision(DispositionDecision decision, Pageable pageable);

    @Query("""
            select count(d) > 0
            from LabDisposition d
            where d.defectReport.productionJob.orderItem.rxOrder.id = :orderId
              and d.decision = :decision
            """)
    boolean existsByOrderIdAndDecision(
            @Param("orderId") Long orderId,
            @Param("decision") DispositionDecision decision);
}
