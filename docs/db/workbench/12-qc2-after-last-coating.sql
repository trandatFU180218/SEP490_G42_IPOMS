-- WHY: QC2 follows the last coating stage of the JOB's route (stage 4 AR Coat, or stage 3 Hard Coat when the
-- route has no AR Coat) and Printing & Packing starts only after QC2 PASS (GBR-QC-03; rule confirmed 27/11).
-- The backend decides the checkpoint from the route (QcGatePolicy, commit cedcfda). Step 07 listed QC2 under
-- stage 5 and moved lenses waiting for QC2 back to PASS_1, which leaves JOBs with a finished last coating
-- stage unable to pass QC2 or start stage 5.
-- WHAT, in one transaction:
-- 1. QC2 becomes step 2 of stage 4 AR Coat again; Packing follows Stamping as step 2 of stage 5.
-- 2. PASS_1 lenses of active JOBs whose last coating stage is finished and whose stage 5 has not started go
--    back to the QC2 queue: PASS_2 when their latest QC2 inspection is a PASS, WAITING_QC2 otherwise.
-- Stops on a customised QC2/Packing route, or when stage 5 already started with PASS_1 lenses, so the
-- production owner can reconcile those JOBs. Re-runnable.
USE `ipoms`;
DELIMITER $$
DROP PROCEDURE IF EXISTS wb_12_qc2_after_last_coating$$
CREATE PROCEDURE wb_12_qc2_after_last_coating()
upgrade: BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  START TRANSACTION;
  IF EXISTS (
    SELECT 1 FROM job_lens lens
    JOIN production_job job ON job.id = lens.production_job_id AND job.status = 'ACTIVE'
    JOIN stage_execution printing ON printing.production_job_id = job.id
    JOIN production_stage stage ON stage.id = printing.stage_id AND stage.stage_no = 5
    WHERE printing.status <> 'NOT_STARTED' AND lens.lens_status = 'PASS_1'
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '12: stage 5 started with PASS_1 lenses. Review these JOBs with the production owner before migration.';
  END IF;

  IF EXISTS (SELECT 1 FROM production_step WHERE id = 16 AND name = 'QC2' AND stage_id = 5 AND seq = 2)
     AND EXISTS (SELECT 1 FROM production_step WHERE id = 17 AND name = 'Packing' AND stage_id = 5 AND seq = 3)
     AND NOT EXISTS (SELECT 1 FROM production_step WHERE stage_id = 4 AND seq = 2) THEN
    UPDATE production_step SET stage_id = 4, seq = 2 WHERE id = 16;
    UPDATE production_step SET seq = 2 WHERE id = 17;
  ELSEIF NOT (EXISTS (SELECT 1 FROM production_step WHERE id = 16 AND name = 'QC2' AND stage_id = 4 AND seq = 2)
              AND EXISTS (SELECT 1 FROM production_step WHERE id = 17 AND name = 'Packing' AND stage_id = 5 AND seq = 2)) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '12: non-baseline QC2/Packing route. Review the configured steps before migrating.';
  END IF;

  UPDATE job_lens lens
  JOIN production_job job ON job.id = lens.production_job_id AND job.status = 'ACTIVE'
  JOIN (
    SELECT se.production_job_id, MAX(ps.stage_no) AS gate_no
    FROM stage_execution se
    JOIN production_stage ps ON ps.id = se.stage_id
    WHERE ps.stage_no > 2 AND ps.stage_no < 5
    GROUP BY se.production_job_id
  ) gate ON gate.production_job_id = job.id
  JOIN stage_execution gate_exec ON gate_exec.production_job_id = job.id
  JOIN production_stage gate_stage ON gate_stage.id = gate_exec.stage_id AND gate_stage.stage_no = gate.gate_no
  JOIN stage_execution printing ON printing.production_job_id = job.id
  JOIN production_stage printing_stage ON printing_stage.id = printing.stage_id AND printing_stage.stage_no = 5
  SET lens.lens_status = CASE
        WHEN (SELECT qi.result FROM qc_inspection qi
              WHERE qi.job_lens_id = lens.id AND qi.checkpoint = 'QC2'
              ORDER BY qi.id DESC LIMIT 1) = 'PASS' THEN 'PASS_2'
        ELSE 'WAITING_QC2'
      END
  WHERE gate_exec.status = 'FINISHED'
    AND printing.status = 'NOT_STARTED'
    AND lens.lens_status = 'PASS_1';
  COMMIT;
END $$
DELIMITER ;
CALL wb_12_qc2_after_last_coating();
DROP PROCEDURE wb_12_qc2_after_last_coating;
