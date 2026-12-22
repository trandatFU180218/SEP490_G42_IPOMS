package vn.ipoms.service.report;

import java.time.Duration;
import java.util.List;

import vn.ipoms.repository.report.ReportRows.AttributedDefects;
import vn.ipoms.repository.report.ReportRows.StageRun;

/**
 * The one definition of the figures shared by Worker Statistics (Lab Leader, UC-LL-11) and Production Statistics
 * (Accountant / Director, UC-AC-12/13). Both read the same stage records ({@code
 * ProductionReportRepository.productionRows}) and defect reports ({@code attributedDefectRows}) for the same half-open
 * day range, so the same worker, period and filters give the same numbers on both screens and both exports.
 * <ul>
 *   <li>Output (lenses): each FINISHED stage record counts the lenses of its JOB (job_lens) within its eye scope, at
 *       every stage, batch stages included; split into exactly one group per record, see {@link #group}.</li>
 *   <li>NG: ng_qty of every stage record, STOPPED ones included (eyes reported defective when the stage was
 *       stopped).</li>
 *   <li>Attributed defects: defect reports naming the worker as responsible, reported in the period.</li>
 *   <li>Abnormally fast: FINISHED records flagged when they were completed (UC-WK-02 step 12.1, under half the standard
 *       minutes stored with the run, {@code StageExecutionPolicy}); never recomputed from the current SC-18 setup.</li>
 * </ul>
 * Only employees with the base role WORKER are counted, on both screens ({@code ProductionReportRepository}).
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
        if (rework) {
            return OutputGroup.REWORK;
        }

        if ("REMAKE".equals(attemptType) || "WARRANTY_REMAKE".equals(attemptType)) {
            return OutputGroup.REMAKE;
        }

        return OutputGroup.ORIGINAL;
    }

    public static OutputGroup group(StageRun run) {
        return group(run.rework(), run.attemptType());
    }

    public static boolean finished(StageRun run) {
        return "FINISHED".equals(run.status());
    }

    /** Abnormally fast: a FINISHED record carrying the flag set when it was completed. */
    public static boolean fast(StageRun run) {
        return finished(run) && run.flagged();
    }

    /** Whole minutes from start to completion, 0 when a time is missing. */
    public static long minutes(StageRun run) {
        return run.startedAt() == null || run.completedAt() == null ? 0
                : Math.max(0, Duration.between(run.startedAt(), run.completedAt()).toMinutes());
    }

    /** The shared figures of a set of stage records and attributed defects. */
    public record Shared(long output, long original, long rework, long remake, long ngQty, long attributedDefects,
                         long fastFinishes) {

        /**
         * The lenses of a record are the eyes the JOB actually has, within the record's eye scope: a one-eye Rework run
         * counts 1, and so does a BOTH run of a one-eye JOB (one-eye Remake).
         */
        public static Shared of(List<StageRun> runs, List<AttributedDefects> defects) {
            long original = 0;
            long rework = 0;
            long remake = 0;
            long ng = 0;
            long fast = 0;

            for (StageRun run : runs) {
                ng += run.ngQty();
                if (!finished(run)) {
                    continue;
                }

                switch (group(run)) {
                    case REWORK -> rework += run.quantity();
                    case REMAKE -> remake += run.quantity();
                    case ORIGINAL -> original += run.quantity();
                }

                if (fast(run)) {
                    fast++;
                }
            }

            long attributed = defects.stream().mapToLong(AttributedDefects::count).sum();
            return new Shared(original + rework + remake, original, rework, remake, ng, attributed, fast);
        }
    }
}
