USE `ipoms`;

-- WHY: UC-AC-07, UC-DR-08 and UC-CS-02 keep the full return reason in the status history.
-- WHAT: allow up to 500 characters in each history entry. Existing entries stay intact.
ALTER TABLE `order_status_history` MODIFY COLUMN `reason` VARCHAR(500) NULL;
