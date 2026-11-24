-- Apply to the existing IPOMS schema.
USE `ipoms`;

-- UC-CS-14: keep an order history for each warranty request.
ALTER TABLE `rx_order`
    ADD INDEX `idx_rx_order_warranty_request` (`warranty_request_id`);

ALTER TABLE `rx_order`
    DROP INDEX `uq_rx_order_warranty_request`;
