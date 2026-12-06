-- Old lens tracking of a warranty request. Apply after 14.
--
-- WHY:
-- * UC-QC-05 step 4.1 (file 02-qc): "Request Physical Lens" needs a reason that CS can read; the backend dropped it.
-- * UC-CS-06 step 7.1: "Received at lab" records the receipt time and the CS employee.
-- WHAT: add warranty_request.physical_lens_reason / physical_lens_requested_by / physical_lens_requested_at
-- and warranty_request.old_lens_received_by / old_lens_received_at (nullable, FK to user_account).
-- A second run is a no-op. After it the schema equals docs/db/ipoms-schema-full.sql.
USE `ipoms`;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_15_warranty_old_lens_tracking$$
CREATE PROCEDURE migrate_15_warranty_old_lens_tracking()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'warranty_request'
                   AND column_name = 'physical_lens_reason') THEN
    ALTER TABLE `warranty_request`
      ADD COLUMN `physical_lens_reason` varchar(500) DEFAULT NULL AFTER `old_lens_status`,
      ADD COLUMN `physical_lens_requested_by` bigint DEFAULT NULL AFTER `physical_lens_reason`,
      ADD COLUMN `physical_lens_requested_at` datetime DEFAULT NULL AFTER `physical_lens_requested_by`,
      ADD COLUMN `old_lens_received_by` bigint DEFAULT NULL AFTER `physical_lens_requested_at`,
      ADD COLUMN `old_lens_received_at` datetime DEFAULT NULL AFTER `old_lens_received_by`,
      ADD KEY `fk_warranty_request_physical_lens_by` (`physical_lens_requested_by`),
      ADD KEY `fk_warranty_request_old_lens_received_by` (`old_lens_received_by`),
      ADD CONSTRAINT `fk_warranty_request_physical_lens_by`
        FOREIGN KEY (`physical_lens_requested_by`) REFERENCES `user_account` (`id`),
      ADD CONSTRAINT `fk_warranty_request_old_lens_received_by`
        FOREIGN KEY (`old_lens_received_by`) REFERENCES `user_account` (`id`);
  END IF;
END$$
DELIMITER ;

CALL migrate_15_warranty_old_lens_tracking();
DROP PROCEDURE migrate_15_warranty_old_lens_tracking;
