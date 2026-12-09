package vn.ipoms.service.production;

import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;

import java.util.Comparator;
import java.util.List;

/**
 * QC checkpoints of a JOB, read from the JOB's own route (its stage executions), never from fixed stage numbers alone
 * (file 00 §3; user 27/11):
 * <ul>
 *   <li>QC1 closes stage 2 Surface (every route has it).</li>
 *   <li>QC2 closes the last stage before stage 5 Printing &amp; Packing: stage 4 AR Coat, or stage 3 Hard Coat when the
 *       route has no AR Coat (Coat One). Printing &amp; Packing starts only after QC2 passed.</li>
 * </ul>
 * Stage numbers are the fixed production_stage.stage_no (seed, DB V11).
 */
public final class QcGatePolicy {

    public static final int SURFACE_STAGE_NO = 2;
    public static final int PRINTING_PACKING_STAGE_NO = 5;

    private QcGatePolicy() {
    }

    /** production_stage.stage_no of an execution; 0 when unknown. */
    public static int stageNoOf(StageExecution execution) {
        return execution != null && execution.getStage() != null && execution.getStage().getStageNo() != null
                ? execution.getStage().getStageNo() : 0;
    }

    /** Finishing this stage sends the lenses to QC1. */
    public static boolean isQc1Gate(StageExecution finished) {
        return stageNoOf(finished) == SURFACE_STAGE_NO;
    }

    /**
     * QC1 may be recorded only when the Surface run that applies to the eye being checked is FINISHED. QC1 records the
     * inspection only: it never completes Surface for the worker. Until runs carry an eye scope every Surface run covers
     * both eyes, so the run that applies is the latest Surface run of the JOB (highest seq, then id).
     */
    public static boolean surfaceFinished(List<StageExecution> route) {
        return route.stream()
                .filter(exec -> stageNoOf(exec) == SURFACE_STAGE_NO)
                .max(Comparator.comparing((StageExecution exec) -> exec.getSeq() == null ? 0 : exec.getSeq())
                        .thenComparing(exec -> exec.getId() == null ? 0L : exec.getId()))
                .map(exec -> exec.getStatus() == StageExecutionStatus.FINISHED)
                .orElse(false);
    }

    /** Finishing this stage sends the lenses to QC2 (route = every execution of the JOB). */
    public static boolean isQc2Gate(StageExecution finished, List<StageExecution> route) {
        Integer gate = qc2GateStageNo(route);
        return gate != null && stageNoOf(finished) == gate;
    }

    /**
     * Stage number closed by QC2: the highest stage after Surface and before Printing &amp; Packing in the route
     * (every route has Hard Coat, so there is always one). Null only for an incomplete route.
     */
    public static Integer qc2GateStageNo(List<StageExecution> route) {
        return route.stream()
                .map(QcGatePolicy::stageNoOf)
                .filter(stageNo -> stageNo > SURFACE_STAGE_NO && stageNo < PRINTING_PACKING_STAGE_NO)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }
}
