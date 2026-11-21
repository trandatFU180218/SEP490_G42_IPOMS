USE `ipoms`;

-- WHY: GBR-SA-04 ends station sessions after a PIN reset while ordinary web sessions keep working.
-- WHAT: add a station-only JWT issue-time cutoff. The default NULL preserves existing sessions.
ALTER TABLE `user_account` ADD COLUMN `station_auth_valid_after` DATETIME NULL;
