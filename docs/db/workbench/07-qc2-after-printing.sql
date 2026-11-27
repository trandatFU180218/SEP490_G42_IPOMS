-- WHY: QC2 belongs after Printing and before Packing (GBR-QC-05).
-- WHAT: relocate only the two baseline steps, atomically. An existing Workbench
-- DB may have custom routing or active jobs on the old route. Report the conflict
-- before changing the route so the owner can reconcile those jobs explicitly.
USE `ipoms`;
DELIMITER $$
DROP PROCEDURE IF EXISTS wb_07_qc2_after_printing$$
CREATE PROCEDURE wb_07_qc2_after_printing()
upgrade: BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  START TRANSACTION;
  IF EXISTS (SELECT 1 FROM production_step WHERE id = 16 AND name = 'QC2' AND stage_id = 5 AND seq = 2)
     AND EXISTS (SELECT 1 FROM production_step WHERE id = 17 AND name = 'Packing' AND stage_id = 5 AND seq = 3) THEN
    COMMIT;
    LEAVE upgrade;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM production_step WHERE id = 16 AND name = 'QC2' AND stage_id = 4 AND seq = 2)
     OR NOT EXISTS (SELECT 1 FROM production_step WHERE id = 17 AND name = 'Packing' AND stage_id = 5 AND seq = 2)
     OR EXISTS (SELECT 1 FROM production_step WHERE stage_id = 5 AND seq = 3) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '07: non-baseline QC2/Packing route. Review the configured steps before migrating.';
  END IF;
  IF EXISTS (
    SELECT 1 FROM job_lens lens
    JOIN production_job job ON job.id = lens.production_job_id
    JOIN stage_execution printing ON printing.production_job_id = job.id
    JOIN production_stage stage ON stage.id = printing.stage_id AND stage.stage_no = 5
    WHERE job.status = 'ACTIVE' AND printing.status IN ('NOT_STARTED', 'IN_PROCESS')
      AND lens.lens_status IN ('WAITING_QC2', 'PASS_2')
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '07: active lenses on the old QC2 route. Review with the production owner before migration.';
  END IF;

  UPDATE production_step SET seq = 3 WHERE id = 17;
  UPDATE production_step SET stage_id = 5, seq = 2 WHERE id = 16;
  COMMIT;
END $$
DELIMITER ;
CALL wb_07_qc2_after_printing();
DROP PROCEDURE wb_07_qc2_after_printing;
