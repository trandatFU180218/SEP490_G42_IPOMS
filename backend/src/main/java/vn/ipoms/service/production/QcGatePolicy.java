package vn.ipoms.service.production;

import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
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
     * QC1 may be recorded only when the Surface run that applies to the eye being checked is FINISHED (decided 10/12).
     * QC1 records the inspection only: it never completes Surface for the worker. The run that applies to an eye is the
     * latest Surface run (highest id) whose eye scope covers it: a run for that eye or for BOTH. {@code route} must be
     * every run of the JOB, not one run per seq: after a one-eye Rework the other eye still reads its earlier run.
     *
     * @param side R or L; BOTH (or blank) requires both eyes
     */
    public static boolean surfaceFinished(List<StageExecution> route, String side) {
        String scope = StageExecutionPolicy.normalizeEye(side, StageExecutionPolicy.EYE_BOTH);
        List<String> eyes = StageExecutionPolicy.EYE_BOTH.equals(scope)
                ? List.of(StageExecutionPolicy.EYE_RIGHT, StageExecutionPolicy.EYE_LEFT) : List.of(scope);
        for (String eye : eyes) {
            boolean finished = route.stream()
                    .filter(exec -> stageNoOf(exec) == SURFACE_STAGE_NO)
                    .filter(exec -> {
                        String runEye = StageExecutionPolicy.normalizeEye(exec.getEye(), StageExecutionPolicy.EYE_BOTH);
                        return StageExecutionPolicy.EYE_BOTH.equals(runEye) || runEye.equals(eye);
                    })
                    .max(Comparator.comparing((StageExecution exec) -> exec.getId() == null ? Long.MAX_VALUE : exec.getId()))
                    .map(exec -> exec.getStatus() == StageExecutionStatus.FINISHED)
                    .orElse(false);
            if (!finished) {
                return false;
            }
        }
        return true;
    }

    /** R or L of a lens; BOTH when the lens has no eye (then both eyes must be ready). */
    public static String sideOf(JobLens lens) {
        return lens != null && lens.getOrderEye() != null && lens.getOrderEye().getSide() != null
                ? lens.getOrderEye().getSide().name() : StageExecutionPolicy.EYE_BOTH;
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
