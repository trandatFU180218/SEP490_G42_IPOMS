package vn.ipoms.service.production;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.StageExecution;

import java.time.Duration;

/**
 * Shared rules for stage duration thresholds, fast-finish flagging, and production worker classification.
 */
public final class StageExecutionPolicy {

    private StageExecutionPolicy() {
    }

    /** Standard duration in minutes for the stage of the given execution. */
    public static int standardMinutes(StageExecution execution) {
        int stageNo = (execution != null && execution.getStage() != null && execution.getStage().getStageNo() != null)
                ? execution.getStage().getStageNo()
                : 1;
        return switch (stageNo) {
            case 1 -> 15;
            case 2 -> 30;
            case 3 -> 20;
            case 4 -> 45;
            case 5 -> 15;
            default -> 20;
        };
    }

    /** True when a finished stage completed in strictly less than half of its standard duration. */
    public static boolean isFastFinish(StageExecution execution) {
        if (execution == null || execution.getStatus() != StageExecutionStatus.FINISHED) {
            return false;
        }
        if (execution.getStartedAt() == null || execution.getCompletedAt() == null) {
            return false;
        }
        long duration = Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMinutes();
        return duration < (standardMinutes(execution) / 2);
    }

    /** True for shop-floor production workers (excludes non-production staff such as Admin and Lab Leader). */
    public static boolean isProductionWorker(Employee employee) {
        if (employee == null || !"PRODUCTION".equalsIgnoreCase(employee.getDepartment())) {
            return false;
        }
        String position = employee.getPosition();
        return position == null
                || (!"LAB_LEADER".equalsIgnoreCase(position.trim()) && !"Lab Leader".equalsIgnoreCase(position.trim()));
    }
}
