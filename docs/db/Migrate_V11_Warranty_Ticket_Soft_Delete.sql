-- Historical upgrade for a database created by an older Migrate_V11.sql.
-- Do NOT run after the current Migrate_V11.sql: that baseline already includes these columns.
USE `ipoms`;

-- UC-CS-07: retain deleted tickets and allow one active ticket per order.
ALTER TABLE `warranty_ticket`
    ADD COLUMN `deleted_at` DATETIME NULL,
    ADD COLUMN `deleted_by` BIGINT NULL,
    ADD COLUMN `delete_reason` VARCHAR(255) NULL,
    ADD COLUMN `active_rx_order_id` BIGINT
        GENERATED ALWAYS AS (
            CASE WHEN `deleted_at` IS NULL THEN `rx_order_id` ELSE NULL END
        ) STORED,
    ADD INDEX `idx_warranty_ticket_rx_order` (`rx_order_id`),
    ADD UNIQUE INDEX `uq_warranty_ticket_active_order` (`active_rx_order_id`),
    ADD CONSTRAINT `fk_warranty_ticket_deleted_by`
        FOREIGN KEY (`deleted_by`) REFERENCES `user_account` (`id`),
    ADD CONSTRAINT `chk_warranty_ticket_delete_metadata` CHECK (
        (`deleted_at` IS NULL AND `deleted_by` IS NULL AND `delete_reason` IS NULL)
        OR
        (`deleted_at` IS NOT NULL AND `deleted_by` IS NOT NULL
            AND `delete_reason` IS NOT NULL AND CHAR_LENGTH(TRIM(`delete_reason`)) > 0)
    );

ALTER TABLE `warranty_ticket`
    DROP INDEX `uq_warranty_ticket_order`;
