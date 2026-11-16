-- Migration V14: Chuyển đổi toàn bộ hệ thống về chuẩn 5 công đoạn sản xuất (A9 / V11)
-- Stage 2 (Surface) chứa cổng QC1 (step 7)
-- Stage 5 (Printing & Packing) chứa cổng QC2 (step 2) và Đóng gói (step 3)
USE `ipoms`;

SET FOREIGN_KEY_CHECKS = 0;

-- 1. Xóa toàn bộ các bước sản xuất cũ
TRUNCATE TABLE `production_step`;

-- 2. Xóa các stage cũ vượt quá 5
DELETE FROM `production_stage` WHERE `id` > 5 OR `stage_no` > 5;

-- 3. Cập nhật CHECK constraint của production_stage về 1..5
ALTER TABLE `production_stage` DROP CHECK `chk_production_stage_no`;
ALTER TABLE `production_stage` ADD CONSTRAINT `chk_production_stage_no` CHECK (`stage_no` BETWEEN 1 AND 5);

-- 4. Chuẩn hóa 5 công đoạn sản xuất
INSERT INTO `production_stage` (`id`, `stage_no`, `name`, `is_batch`) VALUES
  (1, 1, 'Preparation', 0),
  (2, 2, 'Surface', 0),
  (3, 3, 'Hard Coat', 1),
  (4, 4, 'AR Coat', 1),
  (5, 5, 'Printing & Packing', 0)
ON DUPLICATE KEY UPDATE 
  `stage_no` = VALUES(`stage_no`),
  `name` = VALUES(`name`),
  `is_batch` = VALUES(`is_batch`);

-- 5. Seed chuẩn 17 bước sản xuất
INSERT INTO `production_step` (`id`, `stage_id`, `seq`, `name`, `std_minutes`, `is_qc_step`) VALUES
  (1, 1, 1, 'Prepare blank', NULL, 0),
  (2, 1, 2, 'Apply tapping', NULL, 0),
  (3, 1, 3, 'Blocking', NULL, 0),
  (4, 1, 4, 'Wait after blocking', 60, 0),
  (5, 2, 1, 'Generating', NULL, 0),
  (6, 2, 2, 'Polishing', NULL, 0),
  (7, 2, 3, 'Laser engraving', NULL, 0),
  (8, 2, 4, 'Deblocking', NULL, 0),
  (9, 2, 5, 'Cleaning', NULL, 0),
  (10, 2, 6, 'Tinting (optional)', NULL, 0),
  (11, 2, 7, 'QC1', NULL, 1),
  (12, 3, 1, 'Hard coating', NULL, 0),
  (13, 3, 2, 'Curing', 210, 0),
  (14, 4, 1, 'AR coating (HMC)', NULL, 0),
  (15, 5, 1, 'Stamping', 2, 0),
  (16, 5, 2, 'QC2', NULL, 1),
  (17, 5, 3, 'Packing', NULL, 0);

-- 6. Chuẩn hóa lại stage_execution cho các JOB hiện tại về đúng 5 công đoạn
TRUNCATE TABLE `stage_execution`;

-- Job 1 (nếu có): đã hoàn thành Stage 1 & 2
INSERT INTO `stage_execution` (`id`, `production_job_id`, `stage_id`, `seq`, `status`, `worker_id`, `started_at`, `completed_at`)
SELECT 1, 1, 1, 1, 'FINISHED', 1, DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_SUB(NOW(), INTERVAL 90 MINUTE) FROM `production_job` WHERE `id` = 1
UNION ALL SELECT 2, 1, 2, 2, 'FINISHED', 1, DATE_SUB(NOW(), INTERVAL 90 MINUTE), DATE_SUB(NOW(), INTERVAL 30 MINUTE) FROM `production_job` WHERE `id` = 1
UNION ALL SELECT 3, 1, 3, 3, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 1
UNION ALL SELECT 4, 1, 4, 4, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 1
UNION ALL SELECT 5, 1, 5, 5, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 1;

-- Job 2: Stage 1 FINISHED, Stage 2 IN_PROCESS, các stage sau NOT_STARTED
INSERT INTO `stage_execution` (`id`, `production_job_id`, `stage_id`, `seq`, `status`, `worker_id`, `started_at`, `completed_at`)
SELECT 6, 2, 1, 1, 'FINISHED', 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_SUB(NOW(), INTERVAL 30 MINUTE) FROM `production_job` WHERE `id` = 2
UNION ALL SELECT 7, 2, 2, 2, 'IN_PROCESS', 1, DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL FROM `production_job` WHERE `id` = 2
UNION ALL SELECT 8, 2, 3, 3, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 2
UNION ALL SELECT 9, 2, 4, 4, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 2
UNION ALL SELECT 10, 2, 5, 5, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 2;

-- Job 3 (nếu có):
INSERT INTO `stage_execution` (`id`, `production_job_id`, `stage_id`, `seq`, `status`, `worker_id`, `started_at`, `completed_at`)
SELECT 11, 3, 1, 1, 'FINISHED', 1, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_SUB(NOW(), INTERVAL 30 MINUTE) FROM `production_job` WHERE `id` = 3
UNION ALL SELECT 12, 3, 2, 2, 'FINISHED', 1, DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW() FROM `production_job` WHERE `id` = 3
UNION ALL SELECT 13, 3, 3, 3, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 3
UNION ALL SELECT 14, 3, 4, 4, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 3
UNION ALL SELECT 15, 3, 5, 5, 'NOT_STARTED', NULL, NULL, NULL FROM `production_job` WHERE `id` = 3;

-- 7. Chuẩn hóa lại các tuyến công đoạn của đơn hàng mẫu
DELETE FROM `rx_order_stage` WHERE `rx_order_id` = 101;
INSERT INTO `rx_order_stage` (`rx_order_id`, `stage_id`, `set_by`, `set_at`) VALUES
  (101, 1, 1, NOW()),
  (101, 2, 1, NOW()),
  (101, 3, 1, NOW()),
  (101, 4, 1, NOW()),
  (101, 5, 1, NOW());

SET FOREIGN_KEY_CHECKS = 1;
