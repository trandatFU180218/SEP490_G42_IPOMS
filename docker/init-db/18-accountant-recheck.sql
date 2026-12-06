-- Accountant use cases (Report 3 v1.7, UC-AC-05/06 and UC-AC-14). Apply after 16 (17 is reserved for another change; the two are independent).
--
-- WHY:
-- * Permission Matrix row "Credit request | View": Sales, Accountant and Director read credit requests through
--   their own permission. Before, the list accepted DEALER_COMMERCIAL_VIEW, which the Dealer role also holds (UC-DE-05),
--   so a Dealer Head Office account could read every dealer's requests.
-- * UC-AC-14 step 8: the official code is saved "with verified by and verified at".
-- WHAT:
-- * permission 22 CREDIT_REQUEST_VIEW, granted to SALES (3), ACCOUNTANT (8), DIRECTOR (9).
-- * dealer.verified_by (FK user_account, like decided_by elsewhere) and dealer.verified_at; same columns in dealer_aud.
--   Dealers verified before this script keep NULL (the screens show "-").
--
-- Safe to run again: each change is applied only when missing. docker/init-db runs only when the database is created:
-- an existing database (developer machine, Railway) must run this file by hand once.
USE `ipoms`;

INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`)
SELECT 22, 'CREDIT_REQUEST_VIEW', 'View credit requests', 'FINANCE'
WHERE NOT EXISTS (SELECT 1 FROM `permission` WHERE `code` = 'CREDIT_REQUEST_VIEW');

INSERT IGNORE INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id`
  FROM `role` r JOIN `permission` p ON p.`code` = 'CREDIT_REQUEST_VIEW'
 WHERE r.`code` IN ('SALES', 'ACCOUNTANT', 'DIRECTOR');

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_18_accountant_recheck$$
CREATE PROCEDURE migrate_18_accountant_recheck()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'dealer' AND column_name = 'verified_by') THEN
    ALTER TABLE `dealer`
      ADD COLUMN `verified_by` BIGINT NULL COMMENT 'UC-AC-14: account that verified the official code; NULL before 18' AFTER `debt_note`,
      ADD KEY `fk_dealer_verified_by` (`verified_by`),
      ADD CONSTRAINT `fk_dealer_verified_by` FOREIGN KEY (`verified_by`) REFERENCES `user_account` (`id`);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'dealer' AND column_name = 'verified_at') THEN
    ALTER TABLE `dealer`
      ADD COLUMN `verified_at` DATETIME NULL COMMENT 'UC-AC-14: time the official code was saved; NULL before 18' AFTER `verified_by`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'dealer_aud' AND column_name = 'verified_by') THEN
    ALTER TABLE `dealer_aud` ADD COLUMN `verified_by` BIGINT NULL AFTER `debt_note`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'dealer_aud' AND column_name = 'verified_at') THEN
    ALTER TABLE `dealer_aud` ADD COLUMN `verified_at` DATETIME NULL AFTER `verified_by`;
  END IF;
END$$
DELIMITER ;

CALL migrate_18_accountant_recheck();
DROP PROCEDURE migrate_18_accountant_recheck;
