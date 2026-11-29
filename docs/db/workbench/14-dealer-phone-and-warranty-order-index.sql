-- Dealer phone unique and several orders per warranty request. Apply after 13.
--
-- WHY: the backend already relies on both rules, but they lived only in docs/db/Migrate_Dealer_Phone_Unique.sql and
-- docs/db/Migrate_V16_Warranty_Order_Index.sql, so a database built from docker/init-db was behind the code:
-- * UC-SL-03 / GBR-SL-06 (commit c3eb4d4): two dealers must not share a phone number.
-- * UC-CS-14 (commit 88e5e74): one warranty request keeps a history of orders (-BH, -BH2…), so
--   rx_order.warranty_request_id is a plain index instead of UNIQUE; a second warranty order failed with a duplicate key.
-- WHAT: add uq_dealer_phone; add idx_rx_order_warranty_request and drop uq_rx_order_warranty_request.
-- The script stops before any change when dealers already share a phone. A second run is a no-op.
-- After it the schema equals docs/db/ipoms-schema-full.sql.
USE `ipoms`;

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_14_dealer_phone_warranty_orders$$
CREATE PROCEDURE migrate_14_dealer_phone_warranty_orders()
BEGIN
  DECLARE duplicate_phones INT;

  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'dealer' AND index_name = 'uq_dealer_phone') THEN
    SELECT COUNT(*) INTO duplicate_phones FROM (
      SELECT phone FROM dealer GROUP BY phone HAVING COUNT(*) > 1) AS duplicates;
    IF duplicate_phones > 0 THEN
      SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = '14: dealers share a phone number; fix them (SELECT phone FROM dealer GROUP BY phone HAVING COUNT(*) > 1) and run again.';
    END IF;
    ALTER TABLE `dealer` ADD CONSTRAINT `uq_dealer_phone` UNIQUE (`phone`);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'rx_order'
                   AND index_name = 'idx_rx_order_warranty_request') THEN
    ALTER TABLE `rx_order` ADD INDEX `idx_rx_order_warranty_request` (`warranty_request_id`);
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'rx_order'
               AND index_name = 'uq_rx_order_warranty_request') THEN
    ALTER TABLE `rx_order` DROP INDEX `uq_rx_order_warranty_request`;
  END IF;
END$$
DELIMITER ;

CALL migrate_14_dealer_phone_warranty_orders();
DROP PROCEDURE migrate_14_dealer_phone_warranty_orders;
