USE `ipoms`;
SET time_zone = '+07:00';

-- 1. order_status: REJECTED -> RETURNED ---------------------------------
SET @returned_id := (SELECT `id` FROM `order_status` WHERE `code` = 'RETURNED');
SET @rejected_id := (SELECT `id` FROM `order_status` WHERE `code` = 'REJECTED');

-- existing data (dev/test only): rejected orders become returned orders
UPDATE `rx_order`             SET `order_status_id` = @returned_id WHERE `order_status_id` = @rejected_id;
UPDATE `order_status_history` SET `to_status_id`    = @returned_id WHERE `to_status_id`    = @rejected_id;
UPDATE `order_status_history` SET `from_status_id`  = @returned_id WHERE `from_status_id`  = @rejected_id;

DELETE FROM `order_status` WHERE `id` = @rejected_id;
UPDATE `order_status` SET `name` = 'Returned' WHERE `code` = 'RETURNED';
ALTER TABLE `order_status`
  COMMENT = 'The 13 order statuses of Table 2.7 (Rejected merged into Returned, 19/11/2026).';

-- 2. rx_order: close_reason is the reason of a Cancelled order ----------
ALTER TABLE `rx_order`
  MODIFY COLUMN `close_reason` VARCHAR(255) NULL
  COMMENT 'reason of a Cancelled order: Lab Leader in production (UC-LL-08, force majeure) or withdrawal of a returned order by its entrant (UC-DE-13); return reasons are kept in order_status_history.reason';

-- 3. lab_disposition: REJECTED -> CANCELLED -----------------------------
ALTER TABLE `lab_disposition`
  DROP CHECK `chk_lab_disposition_decision`,
  DROP CHECK `chk_lab_disposition_rejected`;

UPDATE `lab_disposition` SET `decision` = 'CANCELLED' WHERE `decision` = 'REJECTED';

ALTER TABLE `lab_disposition`
  ADD CONSTRAINT `chk_lab_disposition_decision`  CHECK (`decision` IN ('REWORK', 'REMAKE', 'CANCELLED')),
  ADD CONSTRAINT `chk_lab_disposition_cancelled` CHECK (`decision` <> 'CANCELLED' OR CHAR_LENGTH(`reason`) >= 20),
  COMMENT = 'Lab Leader''s decision on a defect report: Rework, Remake or Cancelled (Table 2.11, UC-LL-08).';

-- 4. job_lens: REJECTED -> CANCELLED ------------------------------------
ALTER TABLE `job_lens` DROP CHECK `chk_job_lens_status`;

UPDATE `job_lens` SET `lens_status` = 'CANCELLED' WHERE `lens_status` = 'REJECTED';

ALTER TABLE `job_lens` ADD CONSTRAINT `chk_job_lens_status` CHECK (`lens_status` IN (
  'IN_PRODUCTION', 'WAITING_QC1', 'PASS_1', 'FAIL_1', 'WAITING_QC2', 'PASS_2', 'FAIL_2',
  'WAITING_DISPOSITION', 'REWORK', 'REMADE', 'CANCELLED', 'READY_TO_DELIVERY', 'DELIVERED'));

-- 5. cannot_produce_report: comment -------------------------------------
ALTER TABLE `cannot_produce_report`
  COMMENT = 'Lab Leader''s report that an order cannot be produced; CS/Lab then returns the order to its entrant (UC-LL-03, UC-CS-12).';

-- 6. rx_order: delivered_date DATE -> DATETIME --------------------------
ALTER TABLE `rx_order`
  MODIFY COLUMN `delivered_date` DATETIME NULL
  COMMENT 'first On Delivering datetime: debt starts here; settlement FIFO orders delivered earliest first';
