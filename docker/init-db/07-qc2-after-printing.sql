-- WHY: QC2 is performed after Printing and before Packing (GBR-QC-05).
-- WHAT: update the original seeded steps on existing databases. Move Packing first to free slot 2.
UPDATE `production_step` SET `seq` = 3
WHERE `id` = 17 AND `stage_id` = 5 AND `name` = 'Packing' AND `seq` = 2;

UPDATE `production_step` SET `stage_id` = 5
WHERE `id` = 16 AND `stage_id` = 4 AND `name` = 'QC2' AND `seq` = 2;

-- Active jobs that reached QC2 under the old route return to their post-QC1 lens state
-- until Printing finishes. Inspection records and completed production stay intact.
UPDATE `job_lens` lens
JOIN `production_job` job ON job.`id` = lens.`production_job_id`
JOIN `stage_execution` printing ON printing.`production_job_id` = job.`id`
JOIN `production_stage` stage ON stage.`id` = printing.`stage_id` AND stage.`stage_no` = 5
SET lens.`lens_status` = 'PASS_1'
WHERE job.`status` = 'ACTIVE'
  AND printing.`status` IN ('NOT_STARTED', 'IN_PROCESS')
  AND lens.`lens_status` IN ('WAITING_QC2', 'PASS_2');
