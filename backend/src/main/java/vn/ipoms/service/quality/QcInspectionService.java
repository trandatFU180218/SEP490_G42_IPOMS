package vn.ipoms.service.quality;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;

import java.math.BigDecimal;
import java.util.List;

public interface QcInspectionService {

    /**
     * Get lens prescription details to inspect against at Lensmeter (UC-QC-03).
     */
    JobLens getLensInspectionDetail(Long jobLensId);

    /**
     * Record a PASS inspection at QC1 or QC2 (UC-QC-01).
     */
    QcInspection submitQcPass(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, String remarks, Long qcEmployeeId);

    /**
     * Pass all lenses of a JOB at current QC gate (UC-QC-01 / POST /jobs/{id}/qc-pass).
     * {@code inspectorEmployeeId} is an employee id, already resolved from the signed-in account.
     */
    ProductionJob passJobQc(Long jobId, Long inspectorEmployeeId);

    /**
     * Pass all lenses of a JOB at current QC gate with inspection readings (UC-QC-01).
     */
    ProductionJob passJobQc(Long jobId, Long inspectorEmployeeId, java.util.Map<String, Object> body);

    /**
     * Record a FAIL inspection and automatically create DefectReport (UC-QC-02).
     */
    DefectReport submitQcFail(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, Long defectCodeId, Long responsibleStageId, String description, Long qcEmployeeId);

    /**
     * Record a FAIL inspection with responsible worker (required for QC defect reports per UC-QC-02 / MSG-QC-04).
     */
    DefectReport submitQcFail(Long jobLensId, QcCheckpoint checkpoint, BigDecimal sph, BigDecimal cyl, Integer axis, Long defectCodeId, Long responsibleStageId, Long responsibleWorkerId, String description, Long qcEmployeeId);

    /**
     * Worker submits a defect report directly from the workshop station (UC-WK-03).
     */
    DefectReport submitWorkerDefectReport(Long jobLensId, Long defectCodeId, Long responsibleStageId, String description, Long workerEmployeeId);

    /**
     * Query defect reports with filters and pagination (UC-QC-04).
     */
    Page<DefectReport> getDefectReports(Specification<DefectReport> spec, Pageable pageable);

    /**
     * Get defect report detail by ID.
     */
    DefectReport getDefectReportDetail(Long reportId);

    /**
     * Lookup all defect groups.
     */
    List<DefectGroup> listDefectGroups();

    /**
     * Lookup defect codes for a defect group.
     */
    List<DefectCode> listDefectCodesByGroup(Long defectGroupId);
}
