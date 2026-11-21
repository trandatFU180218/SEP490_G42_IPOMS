USE `ipoms`;
SET time_zone = '+07:00';

-- 1. job_lens: remove obsolete WAITING_DISPOSITION status ------------------
-- Worker defect reports now transition affected lenses directly to FAIL_1 / FAIL_2
-- (identical to QC defect reports) and go straight to Lab Leader disposition.
ALTER TABLE `job_lens` DROP CHECK `chk_job_lens_status`;

UPDATE `job_lens`
SET `lens_status` = 'FAIL_1'
WHERE `lens_status` = 'WAITING_DISPOSITION';

ALTER TABLE `job_lens` ADD CONSTRAINT `chk_job_lens_status` CHECK (`lens_status` IN (
  'IN_PRODUCTION', 'WAITING_QC1', 'PASS_1', 'FAIL_1', 'WAITING_QC2', 'PASS_2', 'FAIL_2',
  'REWORK', 'REMADE', 'CANCELLED', 'READY_TO_DELIVERY', 'DELIVERED'));

-- 2. defect_report: worker report includes recommendation, direct to Lab ---
ALTER TABLE `defect_report`
  DROP CHECK `chk_defect_report_recommendation`,
  DROP CHECK `chk_defect_report_qc_recommendation`;

UPDATE `defect_report`
SET `qc_recommendation` = 'REWORK'
WHERE `qc_recommendation` IS NULL OR `qc_recommendation` NOT IN ('REWORK', 'REMAKE');

ALTER TABLE `defect_report`
  MODIFY COLUMN `qc_recommendation` VARCHAR(10) NOT NULL
  COMMENT 'Preliminary recommendation Rework or Remake by QC or Worker (UC-QC-02, UC-WK-03, GBR-QC-09); the Lab Leader decides in lab_disposition';

ALTER TABLE `defect_report`
  ADD CONSTRAINT `chk_defect_report_recommendation` CHECK (`qc_recommendation` IN ('REWORK', 'REMAKE'));
