-- Vietnamese names for the seeded defect groups, defect codes and production steps (user 28/11/2026: the Admin screens
-- "Danh mục lỗi" and "Công đoạn sản xuất" showed the English seed names). Data only, no schema change.
--
-- * Runs after 12 (12 checks the step named 'Packing' before moving QC2), so 01-init.sql keeps its English seed.
-- * Each row is renamed only while it still has its original English seed name: a name the System Admin or the Lab Leader
--   already changed (UC-SA-15, UC-SA-16) is kept, and running the script again changes nothing.
-- * Stage names stay as seeded: the backend maps them to stage codes (Surface, Hard Coat…) and the screens translate them.
--   QC1 / QC2 keep their names (the backend recognises them by name).
-- * PENDING: the workshop names of the steps were proposed by the team (28/11); the factory (chú Thế Anh) confirms them,
--   and the Admin can rename a step on the screen at any time.
USE `ipoms`;

-- Defect groups (GBR-QC-11): same names as the FE labels of the groups.
UPDATE `defect_group` SET `name` = 'Thiết kế'               WHERE `id` = 1 AND `code` = 'G1' AND `name` = 'Design';
UPDATE `defect_group` SET `name` = 'Sai thiết kế'           WHERE `id` = 2 AND `code` = 'G2' AND `name` = 'Wrong design';
UPDATE `defect_group` SET `name` = 'Sai nhập đơn'           WHERE `id` = 3 AND `code` = 'G3' AND `name` = 'Wrong order entry';
UPDATE `defect_group` SET `name` = 'Sai phôi'               WHERE `id` = 4 AND `code` = 'G4' AND `name` = 'Wrong blank';
UPDATE `defect_group` SET `name` = 'Gia công bề mặt'        WHERE `id` = 5 AND `code` = 'G5' AND `name` = 'Surface';
UPDATE `defect_group` SET `name` = 'Phủ cứng'               WHERE `id` = 6 AND `code` = 'G6' AND `name` = 'Hard coat';
UPDATE `defect_group` SET `name` = 'Phủ chống phản quang'   WHERE `id` = 7 AND `code` = 'G7' AND `name` = 'AR coat';
UPDATE `defect_group` SET `name` = 'Khác'                   WHERE `id` = 8 AND `code` = 'G8' AND `name` = 'Other';

-- Default defect code of each group (codes unchanged).
UPDATE `defect_code` SET `name` = 'Lỗi thiết kế'             WHERE `id` = 1 AND `code` = 'DC01'  AND `name` = 'Design defect';
UPDATE `defect_code` SET `name` = 'Sai thiết kế'             WHERE `id` = 2 AND `code` = 'DC02'  AND `name` = 'Wrong design';
UPDATE `defect_code` SET `name` = 'Sai nhập đơn'             WHERE `id` = 3 AND `code` = 'DC03'  AND `name` = 'Wrong order entry';
UPDATE `defect_code` SET `name` = 'Sai phôi'                 WHERE `id` = 4 AND `code` = 'DC04'  AND `name` = 'Wrong blank';
UPDATE `defect_code` SET `name` = 'Lỗi gia công bề mặt'      WHERE `id` = 5 AND `code` = 'DC05'  AND `name` = 'Surface defect';
UPDATE `defect_code` SET `name` = 'Lỗi phủ cứng'             WHERE `id` = 6 AND `code` = 'DC06'  AND `name` = 'Hard coat defect';
UPDATE `defect_code` SET `name` = 'Lỗi phủ chống phản quang' WHERE `id` = 7 AND `code` = 'DC07'  AND `name` = 'AR coat defect';
UPDATE `defect_code` SET `name` = 'Lý do khác'               WHERE `id` = 8 AND `code` = 'OTHER' AND `name` = 'Other reason';

-- Production steps (QC1 = id 11 and QC2 = id 16 keep their names).
UPDATE `production_step` SET `name` = 'Chuẩn bị phôi'          WHERE `id` = 1  AND `name` = 'Prepare blank';
UPDATE `production_step` SET `name` = 'Dán băng bảo vệ'        WHERE `id` = 2  AND `name` = 'Apply tapping';
UPDATE `production_step` SET `name` = 'Gắn khối (blocking)'    WHERE `id` = 3  AND `name` = 'Blocking';
UPDATE `production_step` SET `name` = 'Chờ sau gắn khối'       WHERE `id` = 4  AND `name` = 'Wait after blocking';
UPDATE `production_step` SET `name` = 'Mài tạo bề mặt'         WHERE `id` = 5  AND `name` = 'Generating';
UPDATE `production_step` SET `name` = 'Đánh bóng'              WHERE `id` = 6  AND `name` = 'Polishing';
UPDATE `production_step` SET `name` = 'Khắc laser'             WHERE `id` = 7  AND `name` = 'Laser engraving';
UPDATE `production_step` SET `name` = 'Gỡ khối (deblocking)'   WHERE `id` = 8  AND `name` = 'Deblocking';
UPDATE `production_step` SET `name` = 'Làm sạch'               WHERE `id` = 9  AND `name` = 'Cleaning';
UPDATE `production_step` SET `name` = 'Nhuộm màu (tuỳ chọn)'   WHERE `id` = 10 AND `name` = 'Tinting (optional)';
UPDATE `production_step` SET `name` = 'Phủ cứng'               WHERE `id` = 12 AND `name` = 'Hard coating';
UPDATE `production_step` SET `name` = 'Sấy (curing)'           WHERE `id` = 13 AND `name` = 'Curing';
UPDATE `production_step` SET `name` = 'Phủ AR (HMC)'           WHERE `id` = 14 AND `name` = 'AR coating (HMC)';
UPDATE `production_step` SET `name` = 'In tròng'               WHERE `id` = 15 AND `name` = 'Stamping';
UPDATE `production_step` SET `name` = 'Đóng gói'               WHERE `id` = 17 AND `name` = 'Packing';
