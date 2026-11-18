package vn.ipoms.service.production;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.production.StageExecution;

import java.util.List;

public interface WorkerStationService {

    /**
     * Authenticate worker at workstation station using employee code and station PIN (UC-AU-01).
     */
    Employee authenticateStationWorker(String employeeCode, String pin);

    /**
     * Get queue of jobs waiting for execution at a specific stage (UC-WK-01).
     */
    List<StageExecution> getStationQueue(Long stageId);

    /**
     * Worker scans barcode to start processing a stage (UC-WK-02).
     */
    StageExecution scanStartStage(Long stageExecutionId, Long workerId);

    /**
     * Worker scans barcode to complete processing a stage (UC-WK-02).
     */
    StageExecution scanFinishStage(Long stageExecutionId, Long workerId);

    /**
     * Start processing the current not-started stage of a job (UC-WK-02 / job start).
     */
    StageExecution startJob(Long jobId, Long workerId);

    /**
     * Complete processing the currently in-process stage of a job (UC-WK-02 / job complete).
     */
    StageExecution completeJob(Long jobId, Long workerId);

    /**
     * Remove or hold a job from workstation scan queue with a stop reason (UC-WK-04).
     */
    StageExecution holdJobStage(Long stageExecutionId, String stopReason, Long workerId);

    /**
     * Mark a lens as completed and ready for packaging / delivery (UC-WK-05).
     */
    void markLensReadyToDelivery(Long jobLensId);

    /**
     * Worker/QC scans LensWare job number to inspect parameters, lenses, blank and stages.
     */
    vn.ipoms.dto.response.production.StationJobLookupResponse lookupByJobNo(String jobNo);
}
