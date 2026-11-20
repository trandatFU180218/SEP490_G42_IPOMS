package vn.ipoms.repository.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.quality.DefectReport;

import java.util.List;
import java.util.Optional;

public interface DefectReportRepository extends JpaRepository<DefectReport, Long>, JpaSpecificationExecutor<DefectReport> {

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "defectCode.defectGroup", "responsibleStage", "reportedBy"})
    List<DefectReport> findByProductionJobIdOrderByReportedAtDesc(Long productionJobId);

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "defectCode.defectGroup", "responsibleStage", "reportedBy", "responsibleWorker"})
    Optional<DefectReport> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "defectCode.defectGroup", "responsibleStage", "reportedBy"})
    Page<DefectReport> findBySource(DefectSource source, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"productionJob.orderItem.rxOrder", "defectCode.defectGroup", "responsibleStage", "reportedBy"})
    Page<DefectReport> findAll(Specification<DefectReport> spec, Pageable pageable);

    List<DefectReport> findByResponsibleWorkerId(Long workerId);

    long countByDefectCodeId(Long defectCodeId);
}
