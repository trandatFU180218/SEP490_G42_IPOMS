package vn.ipoms.repository.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.quality.DefectReport;

import java.util.Collection;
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

    @Query("""
            select distinct r.productionJob.id from DefectReport r
            where r.productionJob.id in :jobIds
              and not exists (select 1 from LabDisposition d where d.defectReport.id = r.id)
            """)
    List<Long> findJobIdsWithOpenDefect(@Param("jobIds") Collection<Long> jobIds);

    @Query("""
            select count(r) > 0 from DefectReport r
            where r.productionJob.id = :jobId
              and not exists (select 1 from LabDisposition d where d.defectReport.id = r.id)
            """)
    boolean existsOpenByProductionJobId(@Param("jobId") Long jobId);

    @Query("select a from Attachment a where a.defectReport.id in :reportIds")
    List<Attachment> findPhotosByDefectReportIdIn(@Param("reportIds") Collection<Long> reportIds);

    @Query(value = """
            select r from DefectReport r
            join fetch r.productionJob j
            left join fetch j.orderItem oi
            left join fetch oi.rxOrder o
            left join fetch oi.lensProduct lp
            left join fetch lp.coating
            left join fetch r.defectCode dc
            left join fetch r.responsibleStage
            left join fetch r.responsibleWorker
            left join fetch r.reportedBy
            left join fetch r.qcInspection qi
            left join fetch qi.inspectedBy
            left join LabDisposition d on d.defectReport.id = r.id
            where (:jobId is null or j.id = :jobId)
              and (:decidedOnly = false or d.id is not null)
              and (:awaitingOnly = false or d.id is null)
              and (:filterDecisions = false or d.decision in :decisions)
              and (:keyword is null
                   or lower(o.orderCode) like :keyword
                   or lower(j.jobNo) like :keyword
                   or lower(dc.name) like :keyword)
            order by r.reportedAt desc, r.id desc
            """,
            countQuery = """
            select count(r) from DefectReport r
            join r.productionJob j
            left join j.orderItem oi
            left join oi.rxOrder o
            left join r.defectCode dc
            left join LabDisposition d on d.defectReport.id = r.id
            where (:jobId is null or j.id = :jobId)
              and (:decidedOnly = false or d.id is not null)
              and (:awaitingOnly = false or d.id is null)
              and (:filterDecisions = false or d.decision in :decisions)
              and (:keyword is null
                   or lower(o.orderCode) like :keyword
                   or lower(j.jobNo) like :keyword
                   or lower(dc.name) like :keyword)
            """)
    Page<DefectReport> searchDefectReports(
            @Param("jobId") Long jobId,
            @Param("decidedOnly") boolean decidedOnly,
            @Param("awaitingOnly") boolean awaitingOnly,
            @Param("filterDecisions") boolean filterDecisions,
            @Param("decisions") Collection<DispositionDecision> decisions,
            @Param("keyword") String keyword,
            Pageable pageable);
}
