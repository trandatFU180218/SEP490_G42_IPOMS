package vn.ipoms.service.report;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * The one definition of the figures shared by Worker Statistics (Lab Leader, UC-LL-11) and Production Statistics
 * (Accountant / Director, UC-AC-12/13). Both read the same stage records ({@code AnalyticsRepository.productionRows}) and
 * defect reports ({@code attributedDefectRows}) for the same half-open day range, so the same worker, period and filters
 * give the same numbers on both screens and both exports.
 * <ul>
 *   <li>Output (lenses): each FINISHED stage record counts the lenses of its JOB (job_lens) within its eye scope, at
 *       every stage, batch stages included; split into exactly one group per record, see {@link #group}.</li>
 *   <li>NG: ng_qty of every stage record, STOPPED ones included (eyes reported defective when the stage was stopped).</li>
 *   <li>Attributed defects: defect reports naming the worker as responsible, reported in the period.</li>
 *   <li>Abnormally fast: FINISHED records flagged when they were completed (UC-WK-02 step 12.1, under half the standard
 *       minutes stored with the run, {@code StageExecutionPolicy}); never recomputed from the current SC-18 setup.</li>
 * </ul>
 * Only employees with the base role WORKER are counted, on both screens ({@code AnalyticsRepository}).
 */
public final class WorkerOutputRules {

    private WorkerOutputRules() {
    }

    /** Output group of one stage record. */
    public enum OutputGroup { ORIGINAL, REWORK, REMAKE }

    /**
     * Rework first: the stage done again on the same lens after a Rework decision. Otherwise a JOB on a new blank
     * (REMAKE, WARRANTY_REMAKE) is Remake. Everything else is the original work.
     */
    public static OutputGroup group(boolean rework, String attemptType) {
        if (rework) return OutputGroup.REWORK;
        if ("REMAKE".equals(attemptType) || "WARRANTY_REMAKE".equals(attemptType)) return OutputGroup.REMAKE;
        return OutputGroup.ORIGINAL;
    }

    public static OutputGroup group(Map<String, Object> row) {
        return group(bool(row, "is_rework"), text(row, "attempt_type"));
    }

    public static boolean finished(Map<String, Object> row) {
        return "FINISHED".equals(text(row, "status"));
    }

    /** Abnormally fast: a FINISHED record carrying the flag set when it was completed. */
    public static boolean fast(Map<String, Object> row) {
        return finished(row) && bool(row, "is_flagged");
    }

    /**
     * Lenses of the record: the eyes the JOB actually has, within the record's eye scope (computed in
     * {@code productionRows}). A one-eye Rework run counts 1; a BOTH run of a one-eye JOB (one-eye Remake) counts 1.
     */
    public static int lenses(Map<String, Object> row) {
        return intValue(row, "quantity");
    }

    /** The shared figures of a set of stage records and attributed defect rows (worker_id, stage_id, count). */
    public record Shared(long output, long original, long rework, long remake, long ngQty, long attributedDefects,
                         long fastFinishes) {

        public static Shared of(List<Map<String, Object>> rows, List<Map<String, Object>> defectRows) {
            long original = 0, rework = 0, remake = 0, ng = 0, fast = 0, defects = 0;
            for (var row : rows) {
                ng += intValue(row, "ng_qty");
                if (!finished(row)) continue;
                int lenses = lenses(row);
                switch (group(row)) {
                    case REWORK -> rework += lenses;
                    case REMAKE -> remake += lenses;
                    default -> original += lenses;
                }
                if (fast(row)) fast++;
            }
            for (var row : defectRows) defects += longValue(row, "count");
            return new Shared(original + rework + remake, original, rework, remake, ng, defects, fast);
        }
    }

    public static String text(Map<String, Object> r, String k) {
        Object v = r.get(k);
        return v == null ? null : String.valueOf(v);
    }

    public static long longValue(Map<String, Object> r, String k) {
        return r.get(k) instanceof Number n ? n.longValue() : 0;
    }

    public static int intValue(Map<String, Object> r, String k) {
        return r.get(k) instanceof Number n ? n.intValue() : 0;
    }

    public static boolean bool(Map<String, Object> r, String k) {
        Object v = r.get(k);
        return v instanceof Boolean b ? b : v instanceof Number n && n.intValue() != 0;
    }

    public static LocalDateTime dateTime(Map<String, Object> r, String k) {
        Object v = r.get(k);
        return v instanceof java.sql.Timestamp t ? t.toLocalDateTime() : v instanceof LocalDateTime d ? d : null;
    }
}
