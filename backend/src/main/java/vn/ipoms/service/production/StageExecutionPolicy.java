package vn.ipoms.service.production;

import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Shared rules for latest-per-seq resolution (DR-11), eye-scope matching and fast-finish flagging.
 * <p>
 * Fast-finish rule of UC-WK-02 step 12.1 (decided 10/12): a completed run is abnormally fast when its Start-to-Complete
 * time is strictly under half of the standard minutes in force at completion (active non-QC steps of the stage, SC-18).
 * Compared in seconds, no integer division: 15 standard minutes flag 7 min 29 s, not 7 min 30 s. A stage whose standard
 * is 0 (no step has minutes) is never flagged. Who counts as a worker is decided in the statistics query, not here.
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
     * Current executions of a JOB, by stage and eye (DR-11: Rework appends rows without overwriting history), ordered
     * by {@code seq} then id. For each eye, the current run of a stage is the newest row whose eye scope covers that
     * eye (its own eye or BOTH): after a one-eye Rework the new row is current for that eye while the earlier BOTH row
     * stays current for the other eye, so a {@code seq} may then have two rows. When every row is BOTH (no one-eye
     * Rework) this is one row per {@code seq}, the newest, as before. Rows without {@code seq} come last.
     */
    public static List<StageExecution> latestBySeq(List<StageExecution> executions) {
        if (executions == null || executions.isEmpty()) {
            return List.of();
        }
        boolean anyOneEye = executions.stream().anyMatch(exec -> exec != null && !EYE_BOTH.equals(eyeOf(exec)));
        if (!anyOneEye) {
            return currentRows(executions, EYE_BOTH);
        }
        Map<Integer, List<StageExecution>> bySeq = new TreeMap<>();
        List<StageExecution> withoutSeq = new ArrayList<>();
        for (String eye : List.of(EYE_RIGHT, EYE_LEFT)) {
            for (StageExecution exec : currentRows(executions, eye)) {
                if (exec.getSeq() == null) {
                    if (withoutSeq.stream().noneMatch(e -> e == exec)) withoutSeq.add(exec);
                    continue;
                }
                List<StageExecution> rows = bySeq.computeIfAbsent(exec.getSeq(), k -> new ArrayList<>());
                if (rows.stream().noneMatch(e -> e == exec)) rows.add(exec);
            }
        }
        List<StageExecution> result = new ArrayList<>();
        for (List<StageExecution> rows : bySeq.values()) {
            rows.sort(java.util.Comparator.comparing(StageExecution::getId,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
            result.addAll(rows);
        }
        result.addAll(withoutSeq);
        return result;
    }

    /**
     * One current execution per {@code seq} for one eye: the newest row whose eye scope covers {@code eye} (R or L).
     * For BOTH (or blank) it is the newest row of the {@code seq} whatever its eye, i.e. the run that a new BOTH run
     * replaces. Use it where one row per stage is needed: building a new route, or the stage a decision returns to.
     */
    public static List<StageExecution> currentRows(List<StageExecution> executions, String eye) {
        if (executions == null || executions.isEmpty()) {
            return List.of();
        }
        String scope = normalizeEye(eye, EYE_BOTH);
        Map<Integer, StageExecution> bySeq = new TreeMap<>();
        List<StageExecution> withoutSeq = new ArrayList<>();
        for (StageExecution exec : executions) {
            if (exec == null) {
                continue;
            }
            if (!EYE_BOTH.equals(scope) && !EYE_BOTH.equals(eyeOf(exec)) && !scope.equals(eyeOf(exec))) {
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

    /**
     * False only when the execution is one of the JOB's runs and a newer run replaced it for its eye
     * ({@link #latestBySeq}); a run not found in {@code jobExecutions} is not judged.
     */
    public static boolean isCurrent(StageExecution execution, List<StageExecution> jobExecutions) {
        if (execution == null || jobExecutions == null) {
            return execution != null;
        }
        boolean known = jobExecutions.stream().anyMatch(e -> sameRun(e, execution));
        return !known || latestBySeq(jobExecutions).stream().anyMatch(e -> sameRun(e, execution));
    }

    private static boolean sameRun(StageExecution a, StageExecution b) {
        return a == b || (a != null && a.getId() != null && a.getId().equals(b.getId()));
    }

    /** True when the eye scopes of two runs overlap (BOTH overlaps everything). */
    public static boolean eyesOverlap(StageExecution a, StageExecution b) {
        return eyesOverlap(eyeOf(a), eyeOf(b));
    }

    /** True when two eye scopes (R, L, BOTH) overlap. */
    public static boolean eyesOverlap(String eyeA, String eyeB) {
        String a = normalizeEye(eyeA, EYE_BOTH);
        String b = normalizeEye(eyeB, EYE_BOTH);
        return EYE_BOTH.equals(a) || EYE_BOTH.equals(b) || a.equals(b);
    }

    private static String eyeOf(StageExecution exec) {
        return normalizeEye(exec != null ? exec.getEye() : null, EYE_BOTH);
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

    public static boolean isFastFinish(LocalDateTime startedAt, LocalDateTime completedAt, int standardMinutes) {
        if (startedAt == null || completedAt == null || standardMinutes <= 0) {
            return false;
        }
        long seconds = Duration.between(startedAt, completedAt).getSeconds();
        return seconds * 2 < standardMinutes * 60L;
    }
}
