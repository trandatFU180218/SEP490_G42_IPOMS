package vn.ipoms.service.quality;

import vn.ipoms.entity.quality.LabDisposition;

public interface LabDispositionService {

    /**
     * Execute REWORK decision: specifies return stage, creates an additional StageExecution with is_rework=true (UC-LL-08).
     */
    LabDisposition executeRework(Long defectReportId, Long returnStageId, String reason, Long labLeaderUserId);

    /**
     * Execute REMAKE decision: stops old job, initiates new remake job with incremented attempt_no (UC-LL-08).
     */
    LabDisposition executeRemake(Long defectReportId, String newJobNo, String reason, Long labLeaderUserId);

    /**
     * Execute REJECTED decision (UC-LL-08).
     */
    LabDisposition executeReject(Long defectReportId, String reason, Long labLeaderUserId);
}
