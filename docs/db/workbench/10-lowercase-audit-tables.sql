-- WHY: Envers writes to *_aud. MySQL with case-sensitive table names cannot
-- open the historical *_AUD tables, so audited transactions (including login)
-- fail. Apply after 09, with the application stopped during the upgrade.
-- WHAT: rename the 20 Section C audit tables in one atomic InnoDB RENAME TABLE.
-- Rows, revision IDs, indexes and foreign keys stay attached to the tables.
-- Validate every name before executing DDL. A second run is a no-op.
USE `ipoms`;
DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_10_audit_table_names$$
CREATE PROCEDURE migrate_10_audit_table_names()
BEGIN
  DECLARE finished BOOLEAN DEFAULT FALSE;
  DECLARE target_name, stored_name, intermediate_name VARCHAR(64);
  DECLARE matches_found INT;
  DECLARE problem VARCHAR(128);
  DECLARE renames TEXT DEFAULT '';
  DECLARE audit_tables CURSOR FOR
    SELECT expected.name, COUNT(t.table_name),
           MAX(CASE WHEN t.table_type = 'BASE TABLE' AND t.engine = 'InnoDB' THEN t.table_name END)
    FROM JSON_TABLE('[
      "role_aud","permission_aud","user_account_aud","employee_aud","user_role_aud",
      "role_permission_aud","system_parameter_aud","additional_service_aud","technical_limit_aud",
      "lens_product_aud","dealer_aud","credit_request_aud","payment_request_aud",
      "approval_request_aud","sales_assignment_aud","price_list_aud","price_list_item_aud",
      "production_step_aud","defect_group_aud","defect_code_aud"
    ]', '$[*]' COLUMNS (name VARCHAR(64) PATH '$')) AS expected
    LEFT JOIN information_schema.tables t ON t.table_schema = DATABASE()
      AND BINARY LOWER(t.table_name) = BINARY expected.name
    GROUP BY expected.name ORDER BY expected.name;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished = TRUE;

  OPEN audit_tables;
  read_names: LOOP
    FETCH audit_tables INTO target_name, matches_found, stored_name;
    IF finished THEN LEAVE read_names; END IF;
    IF matches_found <> 1 OR stored_name IS NULL THEN
      SET problem = CONCAT('10: expected exactly one InnoDB audit table for ', target_name,
                           '. Check migrations 02-09 and case collisions.');
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = problem;
    END IF;

    IF BINARY stored_name <> BINARY target_name THEN
      -- An intermediate name also permits a case-only rename on a filesystem
      -- that preserves the spelling but compares table names case-insensitively.
      SET intermediate_name = CONCAT('ipoms_m10_', target_name);
      SET renames = CONCAT(renames, IF(renames = '', '', ', '),
        '`', stored_name, '` TO `', intermediate_name, '`, ',
        '`', intermediate_name, '` TO `', target_name, '`');
    END IF;
  END LOOP;
  CLOSE audit_tables;

  IF renames <> '' THEN
    SET @ipoms_audit_ddl = CONCAT('RENAME TABLE ', renames);
    PREPARE audit_rename FROM @ipoms_audit_ddl;
    EXECUTE audit_rename;
    DEALLOCATE PREPARE audit_rename;
  END IF;
END $$
DELIMITER ;
CALL migrate_10_audit_table_names();
DROP PROCEDURE migrate_10_audit_table_names;
