package vn.ipoms.service.production;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Fast-finish rule of UC-WK-02 step 12.1 (decided 10/12): a completed run is abnormally fast when its Start-to-Complete
 * time is strictly under half of the standard minutes in force at completion (active non-QC steps of the stage, SC-18).
 * Compared in seconds, no integer division: 15 standard minutes flag 7 min 29 s, not 7 min 30 s. A stage whose standard
 * is 0 (no step has minutes) is never flagged.
 */
public final class StageExecutionPolicy {

    private StageExecutionPolicy() {
    }

    public static boolean isFastFinish(LocalDateTime startedAt, LocalDateTime completedAt, int standardMinutes) {
        if (startedAt == null || completedAt == null || standardMinutes <= 0) {
            return false;
        }
        long seconds = Duration.between(startedAt, completedAt).getSeconds();
        return seconds * 2 < standardMinutes * 60L;
    }
}
