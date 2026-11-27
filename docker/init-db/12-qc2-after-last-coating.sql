-- QC2 after the last coating stage of the route, before Printing & Packing. Apply after 11.
--
-- WHY: the confirmed rule (27/11) is QC1 after stage 2 Surface and QC2 after the last coating stage of the
-- JOB's route: stage 4 AR Coat, or stage 3 Hard Coat when the route has no AR Coat (Coat One); stage 5
-- Printing & Packing starts only after QC2 PASS (GBR-QC-03). The backend decides the QC2 checkpoint from the
-- route (QcGatePolicy) since commit cedcfda. Script 07 (and the seed in 01) still list QC2 as a step of
-- stage 5 between Stamping and Packing, and 07 moved lenses waiting for QC2 back to PASS_1, so on such a
-- database a JOB whose last coating stage is finished can neither pass QC2 nor start stage 5.
--
-- WHAT:
-- 1. Step catalogue (shown on Stage Configuration, UC-SA-15): QC2 becomes step 2 of stage 4 AR Coat again
--    and Packing follows Stamping in stage 5. The catalogue has one row per step, so QC2 is listed under
--    AR Coat; for a route without AR Coat the checkpoint still follows Hard Coat (decided by the route).
-- 2. Lenses of active JOBs whose last coating stage is finished and whose stage 5 has not started, and
--    that are PASS_1, return to the QC2 queue: PASS_2 when their latest QC2 inspection is a PASS,
--    WAITING_QC2 otherwise. Inspection records are not changed.
-- Each statement is guarded by the current values, so the script is a no-op when run twice.

-- 1. Step catalogue. QC2 first (AR Coat has only step 1), then Packing takes the freed slot 2 of stage 5.
UPDATE `production_step` SET `stage_id` = 4, `seq` = 2
WHERE `id` = 16 AND `stage_id` = 5 AND `name` = 'QC2' AND `seq` = 2;

UPDATE `production_step` SET `seq` = 2
WHERE `id` = 17 AND `stage_id` = 5 AND `name` = 'Packing' AND `seq` = 3;

-- 2. Lens states of active JOBs. The QC2 gate is the highest stage between Surface and Printing & Packing
--    in the JOB's own route (same rule as QcGatePolicy.qc2GateStageNo).
UPDATE `job_lens` lens
JOIN `production_job` job ON job.`id` = lens.`production_job_id` AND job.`status` = 'ACTIVE'
JOIN (
    SELECT se.`production_job_id`, MAX(ps.`stage_no`) AS gate_no
    FROM `stage_execution` se
    JOIN `production_stage` ps ON ps.`id` = se.`stage_id`
    WHERE ps.`stage_no` > 2 AND ps.`stage_no` < 5
    GROUP BY se.`production_job_id`
) gate ON gate.`production_job_id` = job.`id`
JOIN `stage_execution` gate_exec ON gate_exec.`production_job_id` = job.`id`
JOIN `production_stage` gate_stage ON gate_stage.`id` = gate_exec.`stage_id` AND gate_stage.`stage_no` = gate.gate_no
JOIN `stage_execution` printing ON printing.`production_job_id` = job.`id`
JOIN `production_stage` printing_stage ON printing_stage.`id` = printing.`stage_id` AND printing_stage.`stage_no` = 5
SET lens.`lens_status` = CASE
        WHEN (SELECT qi.`result` FROM `qc_inspection` qi
              WHERE qi.`job_lens_id` = lens.`id` AND qi.`checkpoint` = 'QC2'
              ORDER BY qi.`id` DESC LIMIT 1) = 'PASS' THEN 'PASS_2'
        ELSE 'WAITING_QC2'
    END
WHERE gate_exec.`status` = 'FINISHED'
  AND printing.`status` = 'NOT_STARTED'
  AND lens.`lens_status` = 'PASS_1';

-- Not changed here: JOBs whose stage 5 was already started under the 07 route while their lenses were
-- PASS_1. They need a Lab Leader decision. List them with:
-- SELECT job.`job_no`, lens.`id`, lens.`lens_status`, printing.`status`
-- FROM `job_lens` lens
-- JOIN `production_job` job ON job.`id` = lens.`production_job_id` AND job.`status` = 'ACTIVE'
-- JOIN `stage_execution` printing ON printing.`production_job_id` = job.`id`
-- JOIN `production_stage` ps ON ps.`id` = printing.`stage_id` AND ps.`stage_no` = 5
-- WHERE printing.`status` <> 'NOT_STARTED' AND lens.`lens_status` = 'PASS_1';
