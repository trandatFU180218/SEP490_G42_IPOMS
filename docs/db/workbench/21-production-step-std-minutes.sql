-- Standard minutes of the production steps (SC-18), from the factory process table (chú Thế Anh, 11/12/2026):
-- one order = one pair; half minutes rounded up to 1. Apply after 20.
--
-- WHY: the fast-finish flag compares a run with the sum of the active non-QC steps of its stage (UC-WK-02 step 12.1).
-- Most steps had no minutes, so Surface (stage 2) and AR Coat (stage 4) summed to 0 and could never be flagged.
-- WHAT: fill production_step.std_minutes ONLY where it is NULL, matching the step by stage number and name (the
-- Vietnamese name of init-db 13 or the original English name). A value the Lab Leader already set is kept.
-- Not touched: QC1 and QC2 (QC steps) and "Nhuộm màu (tuỳ chọn)" (optional, stays NULL so orders without tinting
-- keep their standard). The version is bumped on each row filled, as an edit from SC-18 would.
--   Stage 1 Preparation : Chuẩn bị phôi 1, Dán băng bảo vệ 1, Gắn khối 1, Chờ sau gắn khối 60
--   Stage 2 Surface     : Mài tạo bề mặt 5, Đánh bóng 2, Khắc laser 2, Gỡ khối 1, Làm sạch 1
--   Stage 3 Hard Coat   : Phủ cứng 90, Sấy 210
--   Stage 4 AR Coat     : Phủ AR (HMC) 90
--   Stage 5 Printing    : In tròng 2, Đóng gói 1
-- Runs already completed keep the standard stored with them (std_minutes_applied); only later completions use these.
-- A second run changes nothing. No USE: runs on the selected schema. The last SELECT lists the steps of the table
-- above that are still without minutes (a name that did not match); it must return no row.

UPDATE `production_step` ps
  JOIN `production_stage` st ON st.`id` = ps.`stage_id`
  JOIN (
              SELECT 1 AS stage_no, 'Chuẩn bị phôi' AS vi, 'Prepare blank' AS en, 'Chuẩn bị phôi' AS short_name, 1 AS minutes
    UNION ALL SELECT 1, 'Dán băng bảo vệ', 'Apply tapping', 'Dán băng bảo vệ', 1
    UNION ALL SELECT 1, 'Gắn khối (blocking)', 'Blocking', 'Gắn khối', 1
    UNION ALL SELECT 1, 'Chờ sau gắn khối', 'Wait after blocking', 'Chờ sau gắn khối', 60
    UNION ALL SELECT 2, 'Mài tạo bề mặt', 'Generating', 'Mài tạo bề mặt', 5
    UNION ALL SELECT 2, 'Đánh bóng', 'Polishing', 'Đánh bóng', 2
    UNION ALL SELECT 2, 'Khắc laser', 'Laser engraving', 'Khắc laser', 2
    UNION ALL SELECT 2, 'Gỡ khối (deblocking)', 'Deblocking', 'Gỡ khối', 1
    UNION ALL SELECT 2, 'Làm sạch', 'Cleaning', 'Làm sạch', 1
    UNION ALL SELECT 3, 'Phủ cứng', 'Hard coating', 'Phủ cứng', 90
    UNION ALL SELECT 3, 'Sấy (curing)', 'Curing', 'Sấy', 210
    UNION ALL SELECT 4, 'Phủ AR (HMC)', 'AR coating (HMC)', 'Phủ AR', 90
    UNION ALL SELECT 5, 'In tròng', 'Stamping', 'In tròng', 2
    UNION ALL SELECT 5, 'Đóng gói', 'Packing', 'Đóng gói', 1
  ) m ON m.`stage_no` = st.`stage_no` AND ps.`name` IN (m.`vi`, m.`en`, m.`short_name`)
   SET ps.`std_minutes` = m.`minutes`, ps.`version` = ps.`version` + 1
 WHERE ps.`std_minutes` IS NULL AND ps.`is_qc_step` = 0;

-- Check: steps of the table above still without minutes (expected: no row).
SELECT st.`stage_no`, ps.`seq`, ps.`name` AS `step_without_minutes`
  FROM `production_step` ps JOIN `production_stage` st ON st.`id` = ps.`stage_id`
 WHERE ps.`is_qc_step` = 0 AND ps.`std_minutes` IS NULL
   AND ps.`name` NOT IN ('Nhuộm màu (tuỳ chọn)', 'Tinting (optional)');
