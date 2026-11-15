USE `ipoms`;

SET FOREIGN_KEY_CHECKS = 0;

-- 1. Sửa ràng buộc CHECK của bảng production_stage từ 1..7 thành 1..8
ALTER TABLE `production_stage` DROP CHECK `chk_production_stage_no`;
ALTER TABLE `production_stage` ADD CONSTRAINT `chk_production_stage_no` CHECK (`stage_no` BETWEEN 1 AND 8);

-- 2. Cập nhật dữ liệu bảng production_stage thành 8 công đoạn
TRUNCATE TABLE `production_stage`;
INSERT INTO `production_stage` (`id`, `stage_no`, `name`, `is_batch`, `is_active`) VALUES
  (1, 1, 'Preparation', 0, 1),
  (2, 2, 'Surface', 0, 1),
  (3, 3, 'QC1', 0, 1),
  (4, 4, 'Hard Coat', 1, 1),
  (5, 5, 'AR Coat', 1, 1),
  (6, 6, 'Printing', 0, 1),
  (7, 7, 'QC2', 0, 1),
  (8, 8, 'Packing', 0, 1);

-- 3. Phân bổ lại 17 bước con (production_step) vào 8 công đoạn
TRUNCATE TABLE `production_step`;
INSERT INTO `production_step` (`id`, `stage_id`, `seq`, `name`, `std_minutes`, `is_qc_step`, `is_active`) VALUES
  (1, 1, 1, 'Prepare blank', NULL, 0, 1),
  (2, 1, 2, 'Apply tapping', NULL, 0, 1),
  (3, 1, 3, 'Blocking', NULL, 0, 1),
  (4, 1, 4, 'Wait after blocking', 60, 0, 1),
  (5, 2, 1, 'Generating', NULL, 0, 1),
  (6, 2, 2, 'Polishing', NULL, 0, 1),
  (7, 2, 3, 'Laser engraving', NULL, 0, 1),
  (8, 2, 4, 'Deblocking', NULL, 0, 1),
  (9, 2, 5, 'Cleaning', NULL, 0, 1),
  (10, 2, 6, 'Tinting (optional)', NULL, 0, 1),
  (11, 3, 1, 'QC1', NULL, 1, 1),
  (12, 4, 1, 'Hard coating', NULL, 0, 1),
  (13, 4, 2, 'Curing', 210, 0, 1),
  (14, 5, 1, 'AR coating (HMC)', NULL, 0, 1),
  (15, 6, 1, 'Stamping', 2, 0, 1),
  (16, 7, 1, 'QC2', NULL, 1, 1),
  (17, 8, 1, 'Packing', NULL, 0, 1);

-- 4. Cập nhật stage_execution cho các Job hiện tại
TRUNCATE TABLE `stage_execution`;
INSERT INTO `stage_execution` (`id`, `production_job_id`, `stage_id`, `seq`, `status`, `is_rework`, `worker_id`, `started_at`, `completed_at`, `ng_qty`, `is_flagged`) VALUES
  -- Job 1: Đã hoàn thành Preparation & Surface, đang ở checkpoint QC1 (Stage 3) chờ kiểm tra
  (1, 1, 1, 1, 'FINISHED', 0, 1, '2026-11-15 08:00:00', '2026-11-15 08:30:00', 0, 0),
  (2, 1, 2, 2, 'FINISHED', 0, 1, '2026-11-15 08:30:00', '2026-11-15 09:30:00', 0, 0),
  (3, 1, 3, 3, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (4, 1, 4, 4, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (5, 1, 5, 5, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (6, 1, 6, 6, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (7, 1, 7, 7, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (8, 1, 8, 8, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  -- Job 2: Order 202 (tròng 203) - Tuyến HC_AR (đủ 8 stages)
  (9, 2, 1, 1, 'FINISHED', 0, 1, '2026-11-15 09:00:00', '2026-11-15 09:30:00', 0, 0),
  (10, 2, 2, 2, 'IN_PROCESS', 0, 1, '2026-11-15 09:30:00', NULL, 0, 0),
  (11, 2, 3, 3, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (12, 2, 4, 4, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (13, 2, 5, 5, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (14, 2, 6, 6, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (15, 2, 7, 7, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (16, 2, 8, 8, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  -- Job 3: Order 202 (tròng 204) - Tuyến COAT_ONE (không AR, bỏ stage 5)
  (17, 3, 1, 1, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (18, 3, 2, 2, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (19, 3, 3, 3, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (20, 3, 4, 4, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (21, 3, 6, 5, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (22, 3, 7, 6, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0),
  (23, 3, 8, 7, 'NOT_STARTED', 0, NULL, NULL, NULL, 0, 0);

-- 5. Cập nhật rx_order_stage
TRUNCATE TABLE `rx_order_stage`;
INSERT INTO `rx_order_stage` (`rx_order_id`, `stage_id`, `set_by`, `set_at`) VALUES
  (201, 1, 1, '2026-11-14 22:06:37'),
  (201, 2, 1, '2026-11-14 22:06:37'),
  (201, 3, 1, '2026-11-14 22:06:37'),
  (201, 4, 1, '2026-11-14 22:06:37'),
  (201, 5, 1, '2026-11-14 22:06:37'),
  (201, 6, 1, '2026-11-14 22:06:37'),
  (201, 7, 1, '2026-11-14 22:06:37'),
  (201, 8, 1, '2026-11-14 22:06:37'),
  (202, 1, 6, '2026-11-15 20:05:02'),
  (202, 2, 6, '2026-11-15 20:05:02'),
  (202, 3, 6, '2026-11-15 20:05:02'),
  (202, 4, 6, '2026-11-15 20:05:02'),
  (202, 5, 6, '2026-11-15 20:05:02'),
  (202, 6, 6, '2026-11-15 20:05:02'),
  (202, 7, 6, '2026-11-15 20:05:02'),
  (202, 8, 6, '2026-11-15 20:05:02');

SET FOREIGN_KEY_CHECKS = 1;
