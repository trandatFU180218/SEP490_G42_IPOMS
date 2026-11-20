-- WHY: GBR-AC-04 requires an explanatory debt note; GBR-SL-21 requires the date of the transfer
-- entered by Sales, separate from the Accountant's receipt date. GBR-SL-37 uses a five-day warning.
-- WHAT: store both fields in live and audit tables and seed the payment warning parameter.
-- Existing transactions keep an unknown transfer date when the original value was never recorded.
ALTER TABLE `dealer` ADD COLUMN `debt_note` VARCHAR(500) NULL;
ALTER TABLE `dealer_AUD` ADD COLUMN `debt_note` VARCHAR(500) NULL;
ALTER TABLE `payment_request` ADD COLUMN `transfer_date` DATE NULL;
ALTER TABLE `payment_request_AUD` ADD COLUMN `transfer_date` DATE NULL;

INSERT INTO `system_parameter`
    (`param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`)
VALUES ('DUE_SOON_PAYMENT_DAYS', '5', 'INT', '1', '30', 'day', 'Payment due-soon warning period (GBR-SL-37).');
