USE `ipoms`;

-- WHY: GBR-AC-04 requires an explanatory debt note; GBR-SL-21 requires the date of the transfer
-- entered by Sales, separate from the Accountant's receipt date. GBR-SL-37 uses a five-day warning.
-- WHAT: store both fields in live and audit tables and seed the payment warning parameter.
-- Existing transactions keep an unknown transfer date when the original value was never recorded.
-- Local finance builds may already contain just the live columns, with data.
-- Check all existing definitions before the first ALTER and fill only the gaps.
DELIMITER $$
DROP PROCEDURE IF EXISTS wb_08_finance_fields$$
CREATE PROCEDURE wb_08_finance_fields()
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND (
      (table_name IN ('dealer','dealer_AUD') AND column_name = 'debt_note'
        AND (column_type <> 'varchar(500)' OR is_nullable <> 'YES'))
      OR (table_name IN ('payment_request','payment_request_AUD') AND column_name = 'transfer_date'
        AND (data_type <> 'date' OR is_nullable <> 'YES'))
    )
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '08: an existing finance column has a different definition. Review it before migrating.';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'dealer' AND column_name = 'debt_note') THEN
    ALTER TABLE dealer ADD COLUMN debt_note VARCHAR(500) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'dealer_AUD' AND column_name = 'debt_note') THEN
    ALTER TABLE dealer_AUD ADD COLUMN debt_note VARCHAR(500) NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request' AND column_name = 'transfer_date') THEN
    ALTER TABLE payment_request ADD COLUMN transfer_date DATE NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request_AUD' AND column_name = 'transfer_date') THEN
    ALTER TABLE payment_request_AUD ADD COLUMN transfer_date DATE NULL;
  END IF;

INSERT INTO `system_parameter`
    (`param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`)
-- A local admin may already have configured this parameter. Seed only a missing key.
SELECT 'DUE_SOON_PAYMENT_DAYS', '5', 'INT', '1', '30', 'day', 'Payment due-soon warning period (GBR-SL-37).'
WHERE NOT EXISTS (SELECT 1 FROM `system_parameter` WHERE `param_key` = 'DUE_SOON_PAYMENT_DAYS');
END $$
DELIMITER ;
CALL wb_08_finance_fields();
DROP PROCEDURE wb_08_finance_fields;
