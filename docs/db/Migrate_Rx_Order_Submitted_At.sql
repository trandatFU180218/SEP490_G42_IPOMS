USE `ipoms`;

ALTER TABLE `rx_order`
    ADD INDEX `idx_rx_order_dealer_submitted` (`dealer_id`, `submitted_at`),
    ADD INDEX `idx_rx_order_sales_submitted` (`sales_employee_id`, `submitted_at`);

ALTER TABLE `rx_order`
    DROP INDEX `idx_rx_order_dealer_created`,
    DROP INDEX `idx_rx_order_sales`,
    DROP COLUMN `created_at`;

ALTER TABLE `rx_order`
    RENAME INDEX `idx_rx_order_sales_submitted` TO `idx_rx_order_sales`;
