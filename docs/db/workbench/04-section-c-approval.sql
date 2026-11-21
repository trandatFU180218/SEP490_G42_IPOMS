USE `ipoms`;

-- WHY: GBR-DR-09 and DR-25 in SRS v1.6 add a Director decision for discount changes
-- on existing dealers and require the previous discount to be available after the decision.
-- WHAT: enable DEALER_DISCOUNT, snapshot its previous discount and audit that snapshot.
-- Pending uniqueness is by target kind and ID, so both dealer request types share one slot.
ALTER TABLE `approval_request`
  DROP CHECK `chk_approval_request_type`,
  DROP CHECK `chk_approval_request_target`,
  DROP INDEX `uq_approval_request_pending`,
  DROP COLUMN `target_key`,
  ADD COLUMN `current_discount_pct` DECIMAL(5,2) NULL,
  ADD COLUMN `target_key` VARCHAR(30) GENERATED ALWAYS AS
    (CASE WHEN `status` = 'PENDING' THEN
      CASE WHEN `dealer_id` IS NOT NULL THEN CONCAT('DEALER:', `dealer_id`)
           WHEN `rx_order_id` IS NOT NULL THEN CONCAT('ORDER:', `rx_order_id`)
           WHEN `warranty_request_id` IS NOT NULL THEN CONCAT('WARRANTY:', `warranty_request_id`)
      END
    END) STORED,
  ADD UNIQUE KEY `uq_approval_request_pending` (`target_key`),
  ADD CONSTRAINT `chk_approval_request_type` CHECK
    (`request_type` IN ('NEW_DEALER_TERMS', 'DEALER_DISCOUNT', 'ORDER_DISCOUNT', 'WARRANTY_PRICE')),
  ADD CONSTRAINT `chk_approval_request_target` CHECK (
    (`request_type` IN ('NEW_DEALER_TERMS', 'DEALER_DISCOUNT') AND `dealer_id` IS NOT NULL
      AND `rx_order_id` IS NULL AND `warranty_request_id` IS NULL)
    OR (`request_type` = 'ORDER_DISCOUNT' AND `rx_order_id` IS NOT NULL
      AND `dealer_id` IS NULL AND `warranty_request_id` IS NULL)
    OR (`request_type` = 'WARRANTY_PRICE' AND `warranty_request_id` IS NOT NULL
      AND `dealer_id` IS NULL AND `rx_order_id` IS NULL)
  ),
  ADD CONSTRAINT `chk_approval_request_discount_snapshot` CHECK
    (`request_type` <> 'DEALER_DISCOUNT' OR `current_discount_pct` BETWEEN 0 AND 100
      AND `current_discount_pct` IS NOT NULL);

ALTER TABLE `approval_request_AUD` ADD COLUMN `current_discount_pct` DECIMAL(5,2) NULL;
