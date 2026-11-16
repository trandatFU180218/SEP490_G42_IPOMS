-- Migration V13: Bổ sung 2 trạng thái WAITING_QC1 và WAITING_QC2 vào check constraint của job_lens
USE `ipoms`;

ALTER TABLE `job_lens` DROP CHECK `chk_job_lens_status`;

ALTER TABLE `job_lens` ADD CONSTRAINT `chk_job_lens_status` 
  CHECK (`lens_status` IN (
    'IN_PRODUCTION',
    'WAITING_QC1',
    'PASS_1',
    'FAIL_1',
    'WAITING_QC2',
    'PASS_2',
    'FAIL_2',
    'WAITING_DISPOSITION',
    'REWORK',
    'REMADE',
    'REJECTED',
    'READY_TO_DELIVERY',
    'DELIVERED'
  ));
