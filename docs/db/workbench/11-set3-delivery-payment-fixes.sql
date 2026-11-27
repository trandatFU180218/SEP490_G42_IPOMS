USE `ipoms`;

-- Set 3 (Delivery & Payment) fixes, Report 3 v1.7. Apply after 10, with the backend stopped.
--
-- C (FIFO / due date): no change. rx_order.delivered_date is already DATETIME (03).
-- D (transfer_date): no change. chk_payment_request_evidence does not require transfer_date;
--   the column stays nullable and unused (GBR-SL-21: the evidence is only files).
--
-- E - WHY: GBR-SL-22 keeps who cancelled a payment request, when and why on the request itself
-- (UC-SL-17, shown on UC-SL-09). Until now only cancelled_at was a column; the canceller and the
-- reason were only in the Envers revision (audit_revision.user_id / reason).
-- WHAT: add cancelled_by (FK user_account) and cancel_reason (<= 255) to payment_request and its
-- audit table; backfill cancelled requests from their first CANCELLED revision, '(migrated)' when
-- no reason was recorded; then require time and reason for every CANCELLED request.
-- A second run is a no-op. A column that exists with another definition stops the script.
DELIMITER $$
DROP PROCEDURE IF EXISTS wb_11_set3_payment_cancel$$
CREATE PROCEDURE wb_11_set3_payment_cancel()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.tables
                 WHERE table_schema = DATABASE() AND BINARY table_name = 'payment_request_aud') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '11: payment_request_aud not found. Run 10 first.';
  END IF;
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name IN ('payment_request', 'payment_request_aud') AND (
      (column_name = 'cancelled_by' AND (data_type <> 'bigint' OR is_nullable <> 'YES'))
      OR (column_name = 'cancel_reason' AND (column_type <> 'varchar(255)' OR is_nullable <> 'YES'))
    )
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '11: an existing cancel column has a different definition. Review it before migrating.';
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request' AND column_name = 'cancelled_by') THEN
    ALTER TABLE payment_request ADD COLUMN cancelled_by BIGINT NULL AFTER cancelled_at;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request' AND column_name = 'cancel_reason') THEN
    ALTER TABLE payment_request ADD COLUMN cancel_reason VARCHAR(255) NULL AFTER cancelled_by;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request_aud' AND column_name = 'cancelled_by') THEN
    ALTER TABLE payment_request_aud ADD COLUMN cancelled_by BIGINT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'payment_request_aud' AND column_name = 'cancel_reason') THEN
    ALTER TABLE payment_request_aud ADD COLUMN cancel_reason VARCHAR(255) NULL;
  END IF;

  UPDATE payment_request p
    JOIN (SELECT a.id, MIN(a.REV) AS rev FROM payment_request_aud a
          WHERE a.status = 'CANCELLED' GROUP BY a.id) first_cancel ON first_cancel.id = p.id
    JOIN audit_revision r ON r.id = first_cancel.rev
  SET p.cancelled_by  = COALESCE(p.cancelled_by, r.user_id),
      p.cancel_reason = COALESCE(p.cancel_reason, LEFT(NULLIF(TRIM(r.reason), ''), 255)),
      p.cancelled_at  = COALESCE(p.cancelled_at, FROM_UNIXTIME(r.`timestamp` / 1000))
  WHERE p.status = 'CANCELLED';
  UPDATE payment_request
  SET cancel_reason = COALESCE(cancel_reason, '(migrated)'),
      cancelled_at  = COALESCE(cancelled_at, created_at)
  WHERE status = 'CANCELLED';

  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_schema = DATABASE()
                 AND table_name = 'payment_request' AND constraint_name = 'fk_payment_request_cancelled_by') THEN
    ALTER TABLE payment_request ADD CONSTRAINT fk_payment_request_cancelled_by
      FOREIGN KEY (cancelled_by) REFERENCES user_account (id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_schema = DATABASE()
                 AND table_name = 'payment_request' AND constraint_name = 'chk_payment_request_cancelled') THEN
    ALTER TABLE payment_request ADD CONSTRAINT chk_payment_request_cancelled
      CHECK (status <> 'CANCELLED' OR (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL));
  END IF;
END $$
DELIMITER ;
CALL wb_11_set3_payment_cancel();
DROP PROCEDURE wb_11_set3_payment_cancel;
