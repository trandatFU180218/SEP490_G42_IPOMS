-- Eye scope of Rework / Remake (DR-11: Rework appends rows, never overwrites). Apply after 18.
--
-- WHY: the Lab Leader decides Rework / Remake / Cancel per eye (R, L or BOTH) and a Rework creates new stage rows
-- for that eye only, linked to the decision. The code (StageExecution.eye, StageExecution.labDisposition,
-- LabDisposition.eye) reads these columns; until now they were only in docs/db/ipoms-data-demo9.sql, so a database
-- built from docker/init-db lacked them and every read of stage_execution failed.
-- WHAT (same columns and constraints as ipoms-data-demo9.sql):
-- * lab_disposition.eye VARCHAR(10) NOT NULL DEFAULT 'BOTH', CHECK R/L/BOTH. When the column is added, existing
--   decisions take the eye of their defect report (R / L / BOTH), otherwise BOTH.
-- * stage_execution.eye VARCHAR(10) NOT NULL DEFAULT 'BOTH', CHECK R/L/BOTH. Existing rows: BOTH.
-- * stage_execution.lab_disposition_id BIGINT NULL, index + FK to lab_disposition. Existing rows: NULL.
-- No data is deleted. A second run changes nothing. docker/init-db runs only when the database is created: an
-- existing database must run this file by hand once (ipoms-data-demo9.sql does the same and is safe with it).
USE `ipoms`;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_19_rework_eye_scope$$
CREATE PROCEDURE migrate_19_rework_eye_scope()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'lab_disposition' AND column_name = 'eye') THEN
    ALTER TABLE `lab_disposition`
      ADD COLUMN `eye` VARCHAR(10) NOT NULL DEFAULT 'BOTH' COMMENT 'eye scope of the decision: R, L or BOTH' AFTER `decision`;
    UPDATE `lab_disposition` ld JOIN `defect_report` dr ON dr.`id` = ld.`defect_report_id`
       SET ld.`eye` = UPPER(TRIM(dr.`eye`))
     WHERE UPPER(TRIM(dr.`eye`)) IN ('R', 'L', 'BOTH');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE() AND table_name = 'lab_disposition'
                   AND constraint_name = 'chk_lab_disposition_eye') THEN
    ALTER TABLE `lab_disposition` ADD CONSTRAINT `chk_lab_disposition_eye` CHECK (`eye` IN ('R', 'L', 'BOTH'));
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'stage_execution' AND column_name = 'eye') THEN
    ALTER TABLE `stage_execution`
      ADD COLUMN `eye` VARCHAR(10) NOT NULL DEFAULT 'BOTH' COMMENT 'eye scope of this run: R, L or BOTH' AFTER `seq`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE() AND table_name = 'stage_execution'
                   AND constraint_name = 'chk_stage_execution_eye') THEN
    ALTER TABLE `stage_execution` ADD CONSTRAINT `chk_stage_execution_eye` CHECK (`eye` IN ('R', 'L', 'BOTH'));
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'stage_execution' AND column_name = 'lab_disposition_id') THEN
    ALTER TABLE `stage_execution`
      ADD COLUMN `lab_disposition_id` BIGINT NULL COMMENT 'set on rows created by a REWORK decision' AFTER `is_rework`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'stage_execution'
                   AND index_name = 'idx_stage_execution_disposition') THEN
    ALTER TABLE `stage_execution` ADD KEY `idx_stage_execution_disposition` (`lab_disposition_id`);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE() AND table_name = 'stage_execution'
                   AND constraint_name = 'fk_stage_execution_lab_disposition') THEN
    ALTER TABLE `stage_execution`
      ADD CONSTRAINT `fk_stage_execution_lab_disposition` FOREIGN KEY (`lab_disposition_id`) REFERENCES `lab_disposition` (`id`);
  END IF;
END$$
DELIMITER ;

CALL migrate_19_rework_eye_scope();
DROP PROCEDURE migrate_19_rework_eye_scope;
