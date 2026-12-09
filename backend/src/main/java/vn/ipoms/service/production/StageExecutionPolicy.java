package vn.ipoms.service.production;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Shared rules for stage duration thresholds, fast-finish flagging, latest-per-seq resolution (DR-11),
 * eye-scope matching, and production worker classification.
 */
public final class StageExecutionPolicy {

    public static final String EYE_RIGHT = "R";
    public static final String EYE_LEFT = "L";
    public static final String EYE_BOTH = "BOTH";

    private StageExecutionPolicy() {
    }

    /** Normalize an eye scope to R, L, or BOTH (falls back when blank/invalid). */
    public static String normalizeEye(String eye, String fallback) {
        if (eye != null && !eye.isBlank()) {
            String normalized = eye.trim().toUpperCase();
            if (EYE_RIGHT.equals(normalized) || EYE_LEFT.equals(normalized) || EYE_BOTH.equals(normalized)) {
                return normalized;
            }
        }
        if (fallback != null && !fallback.isBlank()) {
            String normalizedFallback = fallback.trim().toUpperCase();
            if (EYE_RIGHT.equals(normalizedFallback) || EYE_LEFT.equals(normalizedFallback) || EYE_BOTH.equals(normalizedFallback)) {
                return normalizedFallback;
            }
        }
        return EYE_BOTH;
    }

    /** True when the given JobLens falls within the eye scope (R, L, or BOTH). */
    public static boolean matchesEye(JobLens lens, String eyeScope) {
        if (lens == null) {
            return false;
        }
        String scope = normalizeEye(eyeScope, EYE_BOTH);
        if (EYE_BOTH.equals(scope)) {
            return true;
        }
        if (lens.getOrderEye() == null || lens.getOrderEye().getSide() == null) {
            return true;
        }
        return scope.equalsIgnoreCase(lens.getOrderEye().getSide().name());
    }

    /** True when a lens has not been superseded (REMADE) or cancelled. */
    public static boolean isActionableLens(JobLens lens) {
        return lens != null
                && lens.getLensStatus() != LensStatus.REMADE
                && lens.getLensStatus() != LensStatus.CANCELLED;
    }

    /**
     * Latest execution per {@code seq} (DR-11: Rework appends new rows without overwriting history),
     * ordered by {@code seq} ascending. Tie-breaks by highest {@code id}, or later list order when {@code id} is null.
     */
    public static List<StageExecution> latestBySeq(List<StageExecution> executions) {
        if (executions == null || executions.isEmpty()) {
            return List.of();
        }
        Map<Integer, StageExecution> bySeq = new TreeMap<>();
        List<StageExecution> withoutSeq = new ArrayList<>();
        for (StageExecution exec : executions) {
            if (exec == null) {
                continue;
            }
            Integer seq = exec.getSeq();
            if (seq == null) {
                withoutSeq.add(exec);
                continue;
            }
            StageExecution prev = bySeq.get(seq);
            if (prev == null || isNewerExecution(exec, prev)) {
                bySeq.put(seq, exec);
            }
        }
        List<StageExecution> result = new ArrayList<>(bySeq.size() + withoutSeq.size());
        result.addAll(bySeq.values());
        result.addAll(withoutSeq);
        return result;
    }

    private static boolean isNewerExecution(StageExecution candidate, StageExecution existing) {
        Long candidateId = candidate.getId();
        Long existingId = existing.getId();
        if (candidateId != null && existingId != null) {
            return candidateId >= existingId;
        }
        // Unsaved/in-memory candidates added later win over existing persisted rows.
        if (candidateId == null && existingId != null) {
            return true;
        }
        return candidateId == null;
    }

    /**
     * Effective lenses across attempts of an order item: for each OrderEye, keeps the lens from the
     * latest attempt (highest {@code attemptNo}, tie-breaking by job id / lens id) so a 1-eye Remake
     * pairs the new eye from the Remake job with the untouched good eye from the parent job.
     */
    public static List<JobLens> effectiveLenses(List<JobLens> allLenses) {
        if (allLenses == null || allLenses.isEmpty()) {
            return List.of();
        }
        Map<String, JobLens> byEyeKey = new LinkedHashMap<>();
        int fallbackIdx = 0;
        for (JobLens lens : allLenses) {
            if (lens == null) {
                continue;
            }
            String key = eyeKeyOf(lens, fallbackIdx++);
            JobLens prev = byEyeKey.get(key);
            if (prev == null || isNewerLens(lens, prev)) {
                byEyeKey.put(key, lens);
            }
        }
        return new ArrayList<>(byEyeKey.values());
    }

    private static String eyeKeyOf(JobLens lens, int fallbackIdx) {
        if (lens.getOrderEye() != null && lens.getOrderEye().getId() != null) {
            return "ID:" + lens.getOrderEye().getId();
        }
        if (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null) {
            Long itemId = lens.getProductionJob() != null && lens.getProductionJob().getOrderItem() != null
                    ? lens.getProductionJob().getOrderItem().getId()
                    : null;
            return "SIDE:" + (itemId != null ? itemId + ":" : "") + lens.getOrderEye().getSide().name();
        }
        return "IDX:" + (lens.getId() != null ? lens.getId() : fallbackIdx);
    }

    private static boolean isNewerLens(JobLens candidate, JobLens existing) {
        ProductionJob cJob = candidate.getProductionJob();
        ProductionJob eJob = existing.getProductionJob();
        int cAttempt = cJob != null && cJob.getAttemptNo() != null ? cJob.getAttemptNo() : 0;
        int eAttempt = eJob != null && eJob.getAttemptNo() != null ? eJob.getAttemptNo() : 0;
        if (cAttempt != eAttempt) {
            return cAttempt > eAttempt;
        }
        long cJobId = cJob != null && cJob.getId() != null ? cJob.getId() : 0L;
        long eJobId = eJob != null && eJob.getId() != null ? eJob.getId() : 0L;
        if (cJobId != eJobId) {
            return cJobId > eJobId;
        }
        long cId = candidate.getId() != null ? candidate.getId() : 0L;
        long eId = existing.getId() != null ? existing.getId() : 0L;
        return cId >= eId;
    }

    /** Eye count represented by a stage execution (1 for single eye, else lens count of job). */
    public static int eyeCount(StageExecution execution, int jobLensCount) {
        String scope = normalizeEye(execution != null ? execution.getEye() : null, EYE_BOTH);
        if (EYE_RIGHT.equals(scope) || EYE_LEFT.equals(scope)) {
            return 1;
        }
        return jobLensCount > 0 ? jobLensCount : 2;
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
