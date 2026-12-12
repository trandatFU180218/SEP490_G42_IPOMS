-- Service and colour columns that were only in docs/db/ipoms-data-demo7.sql. Apply after 19.
--
-- WHY: the code reads additional_service.tint_type, color_feature.is_photochromic, service_rule.photochromic_required
-- and the table rx_order_service (services charged once per order). A database built from docker/init-db or
-- docs/db/ipoms-schema-full.sql lacked them, so the service list and the order detail failed (Unknown column tint_type).
-- WHAT (the schema part of demo7 that init-db / schema-full still missed; data stays in the demo data files):
-- * additional_service.tint_type VARCHAR(20) NULL, CHECK SOLID/GRADIENT/SAMPLE/PHOTO; same column in additional_service_aud.
-- * CHECK chk_additional_service_unit also accepts ORDER (a fee charged once per order, e.g. rush fee).
-- * color_feature.is_photochromic TINYINT(1) NOT NULL DEFAULT 0.
-- * service_rule.photochromic_required TINYINT(1) NOT NULL DEFAULT 0, CHECK required implies allowed.
-- * table rx_order_service (rx_order_id, additional_service_id, unit_price).
-- The warranty columns of demo7 / demo8 (warranty_request physical lens and old lens receipt, warranty_ticket soft
-- delete, dealer phone, -BH order index) are already in 01-init.sql, 14, 15 and schema-full: not repeated here.
-- No data is deleted. A second run changes nothing. Runs on the current database (no USE): select the target schema
-- first. docker/init-db runs only when the database is created; an existing database runs this file by hand once.

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_20_service_color_columns$$
CREATE PROCEDURE migrate_20_service_color_columns()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'additional_service' AND column_name = 'tint_type') THEN
    ALTER TABLE `additional_service` ADD COLUMN `tint_type` VARCHAR(20) NULL AFTER `is_mirror_coating`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE() AND table_name = 'additional_service'
                   AND constraint_name = 'chk_additional_service_tint_type') THEN
    ALTER TABLE `additional_service` ADD CONSTRAINT `chk_additional_service_tint_type`
      CHECK (`tint_type` IN ('SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'));
  END IF;

  IF EXISTS (SELECT 1 FROM information_schema.tables
             WHERE table_schema = DATABASE() AND table_name = 'additional_service_aud')
     AND NOT EXISTS (SELECT 1 FROM information_schema.columns
                     WHERE table_schema = DATABASE() AND table_name = 'additional_service_aud' AND column_name = 'tint_type') THEN
    ALTER TABLE `additional_service_aud` ADD COLUMN `tint_type` VARCHAR(20) NULL AFTER `is_mirror_coating`;
  END IF;

  -- Price unit ORDER: replace the check only while it does not accept ORDER yet.
  IF NOT EXISTS (SELECT 1 FROM information_schema.check_constraints
                 WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_additional_service_unit'
                   AND check_clause LIKE '%ORDER%') THEN
    IF EXISTS (SELECT 1 FROM information_schema.table_constraints
               WHERE constraint_schema = DATABASE() AND table_name = 'additional_service'
                 AND constraint_name = 'chk_additional_service_unit') THEN
      ALTER TABLE `additional_service` DROP CHECK `chk_additional_service_unit`;
    END IF;
    ALTER TABLE `additional_service` ADD CONSTRAINT `chk_additional_service_unit`
      CHECK (`price_unit` IN ('PAIR', 'PIECE', 'ORDER'));
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'color_feature' AND column_name = 'is_photochromic') THEN
    ALTER TABLE `color_feature` ADD COLUMN `is_photochromic` TINYINT(1) NOT NULL DEFAULT 0;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'service_rule' AND column_name = 'photochromic_required') THEN
    ALTER TABLE `service_rule` ADD COLUMN `photochromic_required` TINYINT(1) NOT NULL DEFAULT 0;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints
                 WHERE constraint_schema = DATABASE() AND table_name = 'service_rule'
                   AND constraint_name = 'chk_service_rule_photochromic') THEN
    ALTER TABLE `service_rule` ADD CONSTRAINT `chk_service_rule_photochromic`
      CHECK (`photochromic_required` = 0 OR `photochromic_allowed` = 1);
  END IF;
END$$
DELIMITER ;

CALL migrate_20_service_color_columns();
DROP PROCEDURE migrate_20_service_color_columns;

-- Services charged once for the whole order.
CREATE TABLE IF NOT EXISTS `rx_order_service` (
  `rx_order_id` BIGINT NOT NULL,
  `additional_service_id` BIGINT NOT NULL,
  `unit_price` DECIMAL(15, 0) NOT NULL,
  PRIMARY KEY (`rx_order_id`, `additional_service_id`),
  KEY `fk_rx_order_service_catalog` (`additional_service_id`),
  CONSTRAINT `fk_rx_order_service_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`),
  CONSTRAINT `fk_rx_order_service_catalog` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`),
  CONSTRAINT `chk_rx_order_service_price` CHECK (`unit_price` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Services charged once per order (price unit ORDER).';
