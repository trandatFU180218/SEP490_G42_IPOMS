USE `ipoms`;

-- WHY: creating a dealer requires an atomic sequence for TMP codes. The MySQL baseline lacks that key.
-- WHAT: allow DEALER_TMP and seed its global counter from current and audited temporary dealer codes.
ALTER TABLE `code_sequence`
  DROP CHECK `chk_code_sequence_type`,
  ADD CONSTRAINT `chk_code_sequence_type`
  CHECK (`code_type` IN ('ORDER', 'CR', 'AP', 'PR', 'WT', 'WR', 'SH', 'HC', 'AR', 'DEALER_TMP'));

SET @last_dealer_tmp = (
  SELECT COALESCE(MAX(CAST(SUBSTRING(`dealer_code`, 4) AS UNSIGNED)), 0)
  FROM (
    SELECT `dealer_code` FROM `dealer` WHERE `dealer_code` REGEXP '^TMP[0-9]{1,5}$'
    UNION ALL
    SELECT `dealer_code` FROM `dealer_AUD` WHERE `dealer_code` REGEXP '^TMP[0-9]{1,5}$'
  ) AS temporary_codes
);
INSERT INTO `code_sequence` (`code_type`, `period`, `last_seq`)
VALUES ('DEALER_TMP', '0000', @last_dealer_tmp)
ON DUPLICATE KEY UPDATE `last_seq` = GREATEST(`last_seq`, @last_dealer_tmp);
