-- =====================================================================
-- IPOMS V12 - Administration, permission and audit foundation
-- Approved: 15/11/2026
-- Target  : MySQL 8.4, applied once after docs/db/Migrate_V11.sql
--
-- WHY THIS MIGRATION EXISTS
-- 1. UC-SA-01 requires custom roles to inherit exactly one immutable seeded
--    base role and to receive only a subset of that base role's permissions.
--    V11 stores roles and permissions but cannot distinguish a seeded role
--    from a custom role or persist the inheritance relationship.
-- 2. DR-16, GBR-AC-13, GBR-DR-11 and GBR-SA-06 require durable before/after
--    history, actor, time and reason for sensitive changes. V11 already owns
--    audit_revision and audit_revision_entity; the *_AUD tables below complete
--    the Hibernate Envers storage for the administration foundation.
-- 3. Permission rows are seeded from the SRS Permission Matrix. A custom role
--    may only select permission rows already granted to its base role.
--
-- OPERATIONAL NOTES
-- - Existing role ids 1..10 remain unchanged and become immutable defaults.
-- - No account, role assignment or business record is deleted or rewritten.
-- - Password hashes and station PIN hashes are intentionally NOT copied into
--   audit tables. Credential history must not become an additional secret store.
-- - Soft-deleting a custom role sets is_active = 0 and deleted_at; physical
--   deletion remains forbidden while any user_role row references the role.
-- - MySQL implicitly commits DDL statements, so START TRANSACTION does not make
--   this whole migration atomic. Apply it once to a backed-up V11 schema and
--   stop immediately on error; do not rerun a partially applied migration.
-- =====================================================================

USE `ipoms`;

-- WHAT: validate the seeded IDs used by the permission matrix before the first
-- persistent change. WHY: a local seed may reuse an ID for a different role or
-- permission. Silently merging those records could grant the wrong access.
-- The procedure also stops the remaining statements on the first SQL error.
DELIMITER $$
DROP PROCEDURE IF EXISTS wb_02_admin_foundation $$
CREATE PROCEDURE wb_02_admin_foundation()
BEGIN
IF (SELECT COUNT(*) FROM `role`) <> 10 OR
   (SELECT COUNT(*) FROM `role` WHERE (id, code) IN
      ((1,'DEALER'),(2,'BRANCH'),(3,'SALES'),(4,'CS'),(5,'LAB_LEADER'),
       (6,'QC'),(7,'WORKER'),(8,'ACCOUNTANT'),(9,'DIRECTOR'),(10,'ADMIN'))) <> 10 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '02: unexpected legacy roles. Review role IDs and custom-role inheritance before upgrading.';
END IF;

DROP TEMPORARY TABLE IF EXISTS wb_02_permissions;
CREATE TEMPORARY TABLE wb_02_permissions LIKE `permission`;
INSERT INTO wb_02_permissions (`id`, `code`, `name`, `permission_group`) VALUES
  (1,  'ACCOUNT_MANAGE',              'Manage internal user accounts',            'ACCOUNT'),
  (2,  'ROLE_MANAGE',                 'Manage roles and permissions',              'ACCOUNT'),
  (3,  'EMPLOYEE_MANAGE',             'Manage employee records',                  'ACCOUNT'),
  (4,  'DEALER_COMMERCIAL_VIEW',      'View dealer commercial data',              'DEALER'),
  (5,  'DEALER_FINANCE_VIEW',         'View dealer debt and credit',              'FINANCE'),
  (6,  'DEALER_FINANCE_MANAGE',       'Manage dealer credit terms and Sales',      'FINANCE'),
  (7,  'CREDIT_REQUEST_REVIEW',       'Approve or reject credit requests',         'FINANCE'),
  (8,  'PAYMENT_VIEW',                'View payment requests',                    'FINANCE'),
  (9,  'PAYMENT_RECONCILE',           'Confirm or reject payment requests',        'FINANCE'),
  (10, 'PAYMENT_EXPORT',              'Export payment requests',                  'FINANCE'),
  (11, 'APPROVAL_REQUEST_REVIEW',     'Approve or reject exceptional terms',       'APPROVAL'),
  (12, 'CATALOG_VIEW_INTERNAL',       'Look up finished lenses and blanks',        'CATALOG'),
  (13, 'CATALOG_MANAGE',              'Manage and import the commercial catalog',  'CATALOG'),
  (14, 'PRODUCTION_CONFIG_MANAGE',    'Manage stages routes and defect codes',     'PRODUCTION_CONFIG'),
  (15, 'SYSTEM_PARAMETER_MANAGE',     'Manage system parameters',                 'SYSTEM'),
  (16, 'PRODUCTION_REPORT_VIEW',      'View production statistics',               'REPORT'),
  (17, 'PRODUCTION_REPORT_EXPORT',    'Export production statistics',             'REPORT'),
  (18, 'DASHBOARD_OVERVIEW_VIEW',     'View management overview and product KPIs', 'DASHBOARD'),
  (19, 'DASHBOARD_BLANK_VIEW',        'View blank usage analytics',               'DASHBOARD'),
  (20, 'DASHBOARD_RX_VIEW',           'View RX technical analytics',              'DASHBOARD'),
  (21, 'DASHBOARD_EXPORT',            'Export permitted dashboard data',           'DASHBOARD');

IF EXISTS (
  SELECT 1 FROM wb_02_permissions seed
  JOIN `permission` p ON p.id = seed.id OR p.code = seed.code
  WHERE p.id <> seed.id OR BINARY p.code <> BINARY seed.code
) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '02: existing permission ID/code conflicts with the seed. No role or permission has been changed.';
END IF;

-- ---------------------------------------------------------------------
-- Role inheritance metadata required by UC-SA-01 / GBR-SA-03 / GBR-SA-05.
-- base_role_id: the one seeded role whose permission ceiling a custom role uses.
-- is_default  : protects the ten SRS roles from edit/delete operations.
-- deleted_at  : records when a custom role was soft-deleted; history is retained.
-- ---------------------------------------------------------------------
ALTER TABLE `role`
  ADD COLUMN `base_role_id` BIGINT NULL COMMENT 'WHY: immutable seeded role whose permissions are the ceiling for this custom role (UC-SA-01).' AFTER `id`,
  ADD COLUMN `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'WHY: distinguishes the ten protected SRS roles from administrator-created roles.' AFTER `description`,
  ADD COLUMN `deleted_at` DATETIME NULL COMMENT 'WHY: custom roles use soft delete so assignments and audit history remain traceable.' AFTER `is_active`;

UPDATE `role`
SET `is_default` = 1,
    `base_role_id` = NULL,
    `updated_at` = `updated_at`  -- preserve the last business edit on existing rows
WHERE `id` BETWEEN 1 AND 10
ORDER BY `id` LIMIT 10;

ALTER TABLE `role`
  ADD KEY `idx_role_base` (`base_role_id`),
  ADD CONSTRAINT `fk_role_base_role`
    FOREIGN KEY (`base_role_id`) REFERENCES `role` (`id`),
  ADD CONSTRAINT `chk_role_kind`
    CHECK ((`is_default` = 1 AND `base_role_id` IS NULL AND `deleted_at` IS NULL)
        OR (`is_default` = 0 AND `base_role_id` IS NOT NULL));

-- auth_valid_after invalidates previously issued JWTs after a password/PIN reset,
-- role change or account deactivation (UC-SA-03..05). It avoids a server-side
-- token blacklist while still making subsequent requests re-check account state.
ALTER TABLE `user_account`
  ADD COLUMN `auth_valid_after` DATETIME NULL COMMENT 'WHY: JWTs issued before this time are rejected after role/status/password/PIN administration.' AFTER `last_login_at`;

-- UC-SA-11 permits an Admin to create a lens product manually, independently
-- from FILE-01. V11 made catalog_import_id mandatory, which made that branch
-- impossible. NULL now means "manually maintained"; a non-NULL value still
-- identifies the immutable import version that created/updated the product.
ALTER TABLE `lens_product`
  MODIFY COLUMN `catalog_import_id` BIGINT NULL COMMENT 'NULL = manual UC-SA-11 entry; non-NULL = source FILE-01 import version.';

-- ---------------------------------------------------------------------
-- Stable permission codes for Section C and the shared catalog lookup.
-- These are backend authorities, not UI labels. They remain stable even when
-- a Vietnamese/English display name changes.
-- ---------------------------------------------------------------------
INSERT INTO `permission` (id, code, name, permission_group)
SELECT seed.id, seed.code, seed.name, seed.permission_group
FROM wb_02_permissions seed
WHERE NOT EXISTS (SELECT 1 FROM `permission` p WHERE p.id = seed.id);

-- Seeded role ceilings from SRS Table 4.4. A custom role inherits one of these
-- sets and may remove permissions, but may never add a permission outside it.
INSERT IGNORE INTO `role_permission` (`role_id`, `permission_id`) VALUES
  (1,4),(1,5),(1,8),(1,12),
  (2,12),
  (3,4),(3,5),(3,8),(3,12),
  (4,12),
  (5,12),(5,14),(5,16),(5,19),(5,20),
  (6,12),
  (8,4),(8,5),(8,6),(8,7),(8,8),(8,9),(8,10),(8,12),(8,16),(8,17),
  (9,4),(9,5),(9,7),(9,11),(9,12),(9,16),(9,17),(9,18),(9,19),(9,20),(9,21),
  (10,1),(10,2),(10,3),(10,12),(10,13),(10,14),(10,15);

-- ---------------------------------------------------------------------
-- Envers audit tables for the V12 administration foundation.
-- REV links every row to audit_revision, which stores actor, reason and IP.
-- REVTYPE: 0=create, 1=update, 2=delete. Sensitive credential hashes are absent.
-- ---------------------------------------------------------------------
CREATE TABLE `role_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `base_role_id` BIGINT NULL,
  `code` VARCHAR(30) NULL,
  `name` VARCHAR(100) NULL,
  `description` VARCHAR(255) NULL,
  `is_default` TINYINT(1) NULL,
  `is_active` TINYINT(1) NULL,
  `deleted_at` DATETIME NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_role_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Envers history for roles; reason and actor are stored on audit_revision.';

CREATE TABLE `permission_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `code` VARCHAR(60) NULL,
  `name` VARCHAR(150) NULL,
  `permission_group` VARCHAR(50) NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_permission_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Envers history for stable permission definitions.';

CREATE TABLE `user_account_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `username` VARCHAR(50) NULL,
  `email` VARCHAR(100) NULL,
  `phone` VARCHAR(15) NULL,
  `status` VARCHAR(20) NULL,
  `must_change_password` TINYINT(1) NULL,
  `failed_login_count` TINYINT NULL,
  `locked_until` DATETIME NULL,
  `last_login_at` DATETIME NULL,
  `auth_valid_after` DATETIME NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `deleted_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_user_account_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Account history without password hashes; credential history is intentionally excluded.';

CREATE TABLE `employee_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `user_id` BIGINT NULL,
  `employee_code` VARCHAR(20) NULL,
  `sales_code` VARCHAR(20) NULL,
  `full_name` VARCHAR(100) NULL,
  `phone` VARCHAR(15) NULL,
  `department` VARCHAR(30) NULL,
  `position` VARCHAR(50) NULL,
  `status` VARCHAR(20) NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_employee_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Employee history without station PIN hashes.';

CREATE TABLE `user_role_AUD` (
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `assigned_by` BIGINT NULL,
  `assigned_at` DATETIME NULL,
  PRIMARY KEY (`user_id`, `role_id`, `REV`),
  CONSTRAINT `fk_user_role_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='History of role assignment and removal per user.';

CREATE TABLE `role_permission_AUD` (
  `role_id` BIGINT NOT NULL,
  `permission_id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  PRIMARY KEY (`role_id`, `permission_id`, `REV`),
  CONSTRAINT `fk_role_permission_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='History of permission changes on default and custom roles.';

CREATE TABLE `system_parameter_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `param_key` VARCHAR(60) NULL,
  `param_value` VARCHAR(255) NULL,
  `value_type` VARCHAR(10) NULL,
  `min_value` VARCHAR(30) NULL,
  `max_value` VARCHAR(30) NULL,
  `unit` VARCHAR(10) NULL,
  `description` VARCHAR(255) NULL,
  `updated_by` BIGINT NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_system_parameter_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Before/after history for UC-SA-13; the mandatory reason is stored on audit_revision.';

CREATE TABLE `additional_service_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `service_code` CHAR(6) NULL,
  `name` VARCHAR(150) NULL,
  `service_group_id` BIGINT NULL,
  `retail_price` DECIMAL(15,0) NULL,
  `price_unit` VARCHAR(10) NULL,
  `is_mirror_coating` TINYINT(1) NULL,
  `is_mandatory_over_limit` TINYINT(1) NULL,
  `note` VARCHAR(255) NULL,
  `status` VARCHAR(20) NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_additional_service_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='UC-SA-10 service history; group id is snapshotted and the reason lives on audit_revision.';

CREATE TABLE `technical_limit_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `lens_type_id` BIGINT NULL,
  `refractive_index_id` BIGINT NULL,
  `lens_design_id` BIGINT NULL,
  `sph_min` DECIMAL(5,2) NULL,
  `sph_max` DECIMAL(5,2) NULL,
  `cyl_min` DECIMAL(5,2) NULL,
  `cyl_max` DECIMAL(5,2) NULL,
  `mcomp` DECIMAL(5,2) NULL,
  `is_active` TINYINT(1) NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_technical_limit_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='UC-SA-09 technical-limit history; lookup ids are snapshots and reason is on audit_revision.';

CREATE TABLE `lens_product_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `daisy_code` VARCHAR(30) NULL,
  `name_daisy` VARCHAR(150) NULL,
  `lw_code` VARCHAR(20) NULL,
  `brand_id` BIGINT NULL,
  `lens_type_id` BIGINT NULL,
  `lens_design_id` BIGINT NULL,
  `vision_zone_id` BIGINT NULL,
  `refractive_index_id` BIGINT NULL,
  `lens_material_id` BIGINT NULL,
  `coating_id` BIGINT NULL,
  `lens_color_id` BIGINT NULL,
  `color_feature_id` BIGINT NULL,
  `retail_price_pair` DECIMAL(15,0) NULL,
  `retail_price_piece` DECIMAL(15,0) NULL,
  `status` VARCHAR(20) NULL,
  `catalog_import_id` BIGINT NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_lens_product_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='UC-SA-11 lens history; lookup/import ids are snapshots and the mandatory change reason is on audit_revision.';

CREATE TABLE `dealer_AUD` (
  `id` BIGINT NOT NULL,
  `REV` INT NOT NULL,
  `REVTYPE` TINYINT NULL,
  `dealer_code` VARCHAR(20) NULL,
  `code_status` VARCHAR(15) NULL,
  `name` VARCHAR(150) NULL,
  `tax_code` VARCHAR(13) NULL,
  `address` VARCHAR(255) NULL,
  `phone` VARCHAR(15) NULL,
  `email` VARCHAR(100) NULL,
  `contact_person` VARCHAR(100) NULL,
  `default_discount_pct` DECIMAL(5,2) NULL,
  `credit_limit` DECIMAL(15,0) NULL,
  `payment_term_days` INT NULL,
  `status` VARCHAR(20) NULL,
  `head_office_user_id` BIGINT NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NULL,
  `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`, `REV`),
  CONSTRAINT `fk_dealer_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='UC-AC-14 and future dealer-finance history; actor, time and mandatory reason are stored on audit_revision.';

DROP TEMPORARY TABLE wb_02_permissions;
END $$
DELIMITER ;
CALL wb_02_admin_foundation();
DROP PROCEDURE wb_02_admin_foundation;
