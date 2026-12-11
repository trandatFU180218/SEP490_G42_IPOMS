-- Fast-finish standard kept with each stage run. Apply after 16.
--
-- WHY (decided 10/12/2026, UC-WK-02 step 12.1, SC-18, UC-AC-13): the fast-finish flag and "time against standard"
-- must not change when the Lab Leader later edits the step minutes of SC-18. The standard in force when a run is
-- completed (sum of std_minutes of the active non-QC steps of its stage) is stored with the run; reports and the
-- stage log read it and never recompute.
-- WHAT: add stage_execution.std_minutes_applied (NULL until the run is completed). Existing completed runs that have
-- none get the standard configured at the time this script runs, so their figures stay as they were shown before.
-- is_flagged is not recomputed: flags of past runs stay as stored.
-- No data is deleted. A second run only fills runs still NULL (useful after loading a data-only demo file).
USE `ipoms`;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_17_stage_execution_std_minutes$$
CREATE PROCEDURE migrate_17_stage_execution_std_minutes()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'stage_execution'
                   AND column_name = 'std_minutes_applied') THEN
    ALTER TABLE `stage_execution`
      ADD COLUMN `std_minutes_applied` SMALLINT NULL
        COMMENT 'standard minutes in force at completion (active non-QC steps, SC-18); flag and time-vs-standard read it'
        AFTER `is_flagged`;
  END IF;

  UPDATE `stage_execution` se
     SET se.`std_minutes_applied` = (SELECT COALESCE(SUM(st.`std_minutes`), 0) FROM `production_step` st
                                      WHERE st.`stage_id` = se.`stage_id` AND st.`is_active` = 1 AND st.`is_qc_step` = 0)
   WHERE se.`std_minutes_applied` IS NULL AND se.`completed_at` IS NOT NULL;
END$$
DELIMITER ;

CALL migrate_17_stage_execution_std_minutes();
DROP PROCEDURE migrate_17_stage_execution_std_minutes;
