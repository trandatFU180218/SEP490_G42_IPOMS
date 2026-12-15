package vn.ipoms.service.quality;

import vn.ipoms.entity.quality.LabDisposition;

import java.util.List;

public interface LabDispositionService {

    /**
     * Execute REWORK decision: specifies return stage, creates new StageExecution rows linked to disposition (UC-LL-08, DR-11).
     */
    LabDisposition executeRework(Long defectReportId, Long returnStageId, String reason, Long labLeaderUserId);

    /**
     * Execute REWORK decision with explicit eye scope (R / L / BOTH; defaults to defect report eye when null).
     */
    LabDisposition executeRework(Long defectReportId, Long returnStageId, String eye, String reason, Long labLeaderUserId);

    /**
     * Execute REMAKE decision: initiates new remake job with incremented attempt_no (UC-LL-08).
     */
    LabDisposition executeRemake(Long defectReportId, String newJobNo, String reason, Long labLeaderUserId);

    /**
     * Execute REMAKE decision with customized blank and route stages.
     */
    LabDisposition executeRemake(Long defectReportId, String newJobNo, Long blankId, List<Long> stageIds, String reason, Long labLeaderUserId);

    /**
     * Execute REMAKE decision with customized blank, route stages, and eye scope (R / L / BOTH).
     */
    LabDisposition executeRemake(Long defectReportId, String newJobNo, Long blankId, List<Long> stageIds, String eye, String reason, Long labLeaderUserId);

    /**
     * Execute REJECTED decision (UC-LL-08).
     */
    LabDisposition executeReject(Long defectReportId, String reason, Long labLeaderUserId);

    /**
     * Execute REJECTED decision with explicit eye scope (R / L / BOTH).
     */
    LabDisposition executeReject(Long defectReportId, String eye, String reason, Long labLeaderUserId);
}
