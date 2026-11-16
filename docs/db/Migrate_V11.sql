-- =====================================================================
-- IPOMS – Database schema V11 (baseline for SRS v1.6 / ERD v1.6)      13/11/2026
-- Target : MySQL 8.4 LTS (min 8.0.16 for CHECK), InnoDB, utf8mb4_0900_ai_ci
-- Times  : Asia/Ho_Chi_Minh (UTC+7) in every DATETIME column (NFR 2.6); Vietnam has no daylight saving, so +07:00 is fixed.
--          Backend must use the same zone: JVM -Duser.timezone=Asia/Ho_Chi_Minh, AppConstants.ZONE_ID = Asia/Ho_Chi_Minh,
--          spring.jpa.properties.hibernate.jdbc.time_zone=Asia/Ho_Chi_Minh (columns are DATETIME, so MySQL stores the value as sent).
--          MySQL server (my.cnf): default-time-zone='+07:00' so that DEFAULT CURRENT_TIMESTAMP is also Vietnam time.
--          audit_revision.timestamp is epoch milliseconds (zone-independent).
-- Money  : DECIMAL(15,0) VND, VAT included (DR-15).
-- Audit  : Hibernate Envers (audit_revision + audit_revision_entity here; *_AUD tables generated in V12).
-- Tables : 60 business + 4 technical, 142 foreign keys, 117 CHECK constraints
-- Import into an EMPTY schema: CREATE TABLE has no IF NOT EXISTS on purpose.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `ipoms` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `ipoms`;
SET NAMES utf8mb4;
SET time_zone = '+07:00';
SET SESSION sql_mode = 'STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION,ONLY_FULL_GROUP_BY';


-- ---------------------------------------------------------------- A. ACCOUNT & ACCESS

CREATE TABLE `user_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(50) NOT NULL,
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  `email` VARCHAR(100) NULL,
  `phone` VARCHAR(15) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `must_change_password` TINYINT(1) NOT NULL DEFAULT 0,
  `failed_login_count` TINYINT NOT NULL DEFAULT 0,
  `locked_until` DATETIME NULL,
  `last_login_at` DATETIME NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted_at` DATETIME NULL COMMENT 'soft delete (DR-08)',
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_user_account_username` (`username`),
  UNIQUE KEY `uq_user_account_email` (`email`),
  CONSTRAINT `chk_user_account_status` CHECK (`status` IN ('ACTIVE', 'LOCKED', 'INACTIVE')),
  CONSTRAINT `chk_user_account_failed` CHECK (`failed_login_count` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Login account of every web user: staff, dealer head office, branch (UC-AU, UC-SA-02).';

CREATE TABLE `role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(30) NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `description` VARCHAR(255) NULL,
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_role_code` (`code`),
  UNIQUE KEY `uq_role_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Business role (10 seeded roles of section 4.1).';

CREATE TABLE `permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(60) NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `permission_group` VARCHAR(50) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_permission_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Permission code checked by the API (@PreAuthorize).';

CREATE TABLE `user_role` (
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  `assigned_by` BIGINT NULL,
  `assigned_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`, `role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Roles held by a user account (N-N).';

CREATE TABLE `role_permission` (
  `role_id` BIGINT NOT NULL,
  `permission_id` BIGINT NOT NULL,
  PRIMARY KEY (`role_id`, `permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Permissions granted to a role (N-N).';

CREATE TABLE `employee` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL COMMENT 'web account, optional',
  `employee_code` VARCHAR(20) NOT NULL,
  `sales_code` VARCHAR(20) NULL COMMENT 'Sales only, used in the order code (GBR-CM-16)',
  `full_name` VARCHAR(100) NOT NULL,
  `phone` VARCHAR(15) NULL,
  `department` VARCHAR(30) NOT NULL,
  `position` VARCHAR(50) NULL,
  `pin_hash` VARCHAR(100) NULL COMMENT 'BCrypt of the station PIN',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_employee_user` (`user_id`),
  UNIQUE KEY `uq_employee_code` (`employee_code`),
  UNIQUE KEY `uq_employee_sales_code` (`sales_code`),
  CONSTRAINT `chk_employee_status` CHECK (`status` IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Internal staff; production workers may have no web account and sign in at stations with code + PIN.';


-- ---------------------------------------------------------------- B. DEALER, CREDIT & APPROVAL

CREATE TABLE `dealer` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dealer_code` VARCHAR(20) NOT NULL COMMENT 'TMP + digits until verified (DR-23)',
  `code_status` VARCHAR(15) NOT NULL DEFAULT 'TO_VERIFY',
  `name` VARCHAR(150) NOT NULL,
  `tax_code` VARCHAR(13) NULL COMMENT 'required before ordering (DR-03)',
  `address` VARCHAR(255) NOT NULL,
  `phone` VARCHAR(15) NOT NULL,
  `email` VARCHAR(100) NOT NULL,
  `contact_person` VARCHAR(100) NOT NULL,
  `default_discount_pct` DECIMAL(5,2) NOT NULL DEFAULT 0,
  `credit_limit` DECIMAL(15,0) NOT NULL DEFAULT 5000000 COMMENT 'between min and max credit limit parameters (DR-20)',
  `payment_term_days` SMALLINT NULL COMMENT 'NULL = default RX payment term (GBR-AC-06)',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING_APPROVAL',
  `head_office_user_id` BIGINT NOT NULL,
  `created_by` BIGINT NOT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_dealer_code` (`dealer_code`),
  UNIQUE KEY `uq_dealer_tax_code` (`tax_code`),
  UNIQUE KEY `uq_dealer_head_office_user` (`head_office_user_id`),
  CONSTRAINT `chk_dealer_code_status` CHECK (`code_status` IN ('TO_VERIFY', 'VERIFIED')),
  CONSTRAINT `chk_dealer_status` CHECK (`status` IN ('PENDING_APPROVAL', 'ACTIVE', 'REJECTED', 'INACTIVE')),
  CONSTRAINT `chk_dealer_discount` CHECK (`default_discount_pct` BETWEEN 0 AND 100),
  CONSTRAINT `chk_dealer_credit_limit` CHECK (`credit_limit` >= 0),
  CONSTRAINT `chk_dealer_payment_term` CHECK (`payment_term_days` IS NULL OR `payment_term_days` BETWEEN 1 AND 365),
  CONSTRAINT `chk_dealer_tax_code` CHECK (`tax_code` IS NULL OR `tax_code` REGEXP '^([0-9]{10}|[0-9]{13})$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='B2B customer (optical shop or chain).';

CREATE TABLE `branch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dealer_id` BIGINT NOT NULL,
  `branch_code` VARCHAR(10) NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `address` VARCHAR(255) NOT NULL,
  `receiver_name` VARCHAR(100) NOT NULL,
  `phone` VARCHAR(15) NOT NULL,
  `email` VARCHAR(100) NULL,
  `user_id` BIGINT NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_by` BIGINT NOT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_branch_dealer_code` (`dealer_id`, `branch_code`),
  UNIQUE KEY `uq_branch_user` (`user_id`),
  UNIQUE KEY `uq_branch_id_dealer` (`id`, `dealer_id`),
  CONSTRAINT `chk_branch_status` CHECK (`status` IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Delivery point of a dealer with its own ordering account (GBR-SL-05).';

CREATE TABLE `sales_assignment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dealer_id` BIGINT NOT NULL,
  `sales_employee_id` BIGINT NOT NULL,
  `start_at` DATETIME NOT NULL,
  `end_at` DATETIME NULL COMMENT 'NULL = current',
  `reason` VARCHAR(255) NULL,
  `assigned_by` BIGINT NULL,
  `current_flag` TINYINT GENERATED ALWAYS AS (CASE WHEN `end_at` IS NULL THEN 1 END) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_sales_assignment_current` (`dealer_id`, `current_flag`),
  KEY `idx_sales_assignment_employee` (`sales_employee_id`, `end_at`),
  CONSTRAINT `chk_sales_assignment_period` CHECK (`end_at` IS NULL OR `end_at` >= `start_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='History of the Sales in charge of a dealer; exactly one current row (DR-18).';

CREATE TABLE `credit_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_code` VARCHAR(20) NOT NULL COMMENT 'CR-YYMM-Seq (GBR-CM-28)',
  `dealer_id` BIGINT NOT NULL,
  `rx_order_id` BIGINT NULL,
  `request_type` VARCHAR(20) NOT NULL,
  `proposed_limit` DECIMAL(15,0) NULL,
  `snap_credit_limit` DECIMAL(15,0) NOT NULL,
  `snap_current_debt` DECIMAL(15,0) NOT NULL,
  `snap_credit_used` DECIMAL(15,0) NOT NULL,
  `reason` VARCHAR(500) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` BIGINT NULL COMMENT 'NULL = created by the system on submission',
  `requested_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` BIGINT NULL,
  `decided_at` DATETIME NULL,
  `decision_note` VARCHAR(500) NULL,
  `pending_order_key` BIGINT GENERATED ALWAYS AS (CASE WHEN `status` = 'PENDING' THEN `rx_order_id` END) STORED,
  `pending_raise_key` BIGINT GENERATED ALWAYS AS (CASE WHEN `status` = 'PENDING' AND `request_type` = 'RAISE_LIMIT' THEN `dealer_id` END) STORED,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_credit_request_code` (`request_code`),
  UNIQUE KEY `uq_credit_request_pending_order` (`pending_order_key`),
  UNIQUE KEY `uq_credit_request_pending_raise` (`pending_raise_key`),
  KEY `idx_credit_request_status` (`status`, `requested_at`),
  CONSTRAINT `chk_credit_request_code_format` CHECK (`request_code` REGEXP '^CR-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_credit_request_type` CHECK (`request_type` IN ('RELEASE_HELD_ORDER', 'RAISE_LIMIT')),
  CONSTRAINT `chk_credit_request_status` CHECK (`status` IN ('PENDING', 'APPROVED', 'REJECTED', 'CLOSED')),
  CONSTRAINT `chk_credit_request_target` CHECK ((`request_type` = 'RELEASE_HELD_ORDER' AND `rx_order_id` IS NOT NULL) OR (`request_type` = 'RAISE_LIMIT' AND `rx_order_id` IS NULL AND `proposed_limit` IS NOT NULL)),
  CONSTRAINT `chk_credit_request_decision` CHECK (`status` NOT IN ('APPROVED', 'REJECTED') OR (`decided_by` IS NOT NULL AND `decided_at` IS NOT NULL)),
  CONSTRAINT `chk_credit_request_reject_note` CHECK (`status` <> 'REJECTED' OR `decision_note` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Release an order held On Hold - Credit or raise a credit limit; decided by the Accountant or the Director (DR-21, UC-AC-07).';

CREATE TABLE `approval_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_code` VARCHAR(20) NOT NULL,
  `request_type` VARCHAR(20) NOT NULL,
  `dealer_id` BIGINT NULL,
  `rx_order_id` BIGINT NULL,
  `warranty_request_id` BIGINT NULL,
  `requested_value` DECIMAL(15,2) NOT NULL COMMENT 'discount % or price per eye',
  `permitted_value` DECIMAL(15,2) NULL COMMENT 'permitted maximum at request time',
  `reason` VARCHAR(500) NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` BIGINT NOT NULL,
  `requested_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` BIGINT NULL,
  `decided_at` DATETIME NULL,
  `decision_note` VARCHAR(500) NULL,
  `target_key` VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN `status` = 'PENDING' THEN CONCAT(`request_type`, ':', COALESCE(`dealer_id`, `rx_order_id`, `warranty_request_id`)) END) STORED,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_approval_request_code` (`request_code`),
  UNIQUE KEY `uq_approval_request_pending` (`target_key`),
  KEY `idx_approval_request_status` (`status`, `requested_at`),
  CONSTRAINT `chk_approval_request_code_format` CHECK (`request_code` REGEXP '^AP-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_approval_request_type` CHECK (`request_type` IN ('NEW_DEALER_TERMS', 'ORDER_DISCOUNT', 'WARRANTY_PRICE')),
  CONSTRAINT `chk_approval_request_status` CHECK (`status` IN ('PENDING', 'APPROVED', 'REJECTED', 'CLOSED')),
  CONSTRAINT `chk_approval_request_target` CHECK ((`request_type` = 'NEW_DEALER_TERMS' AND `dealer_id` IS NOT NULL AND `rx_order_id` IS NULL AND `warranty_request_id` IS NULL) OR (`request_type` = 'ORDER_DISCOUNT' AND `rx_order_id` IS NOT NULL AND `dealer_id` IS NULL AND `warranty_request_id` IS NULL) OR (`request_type` = 'WARRANTY_PRICE' AND `warranty_request_id` IS NOT NULL AND `dealer_id` IS NULL AND `rx_order_id` IS NULL)),
  CONSTRAINT `chk_approval_request_decision` CHECK (`status` NOT IN ('APPROVED', 'REJECTED') OR (`decided_by` IS NOT NULL AND `decided_at` IS NOT NULL)),
  CONSTRAINT `chk_approval_request_reject_note` CHECK (`status` <> 'REJECTED' OR `decision_note` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Director approval: new dealer terms, order discount above the maximum, preferential warranty remake price (DR-25).';


-- ---------------------------------------------------------------- G. PAYMENT

CREATE TABLE `payment_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_code` VARCHAR(20) NOT NULL,
  `dealer_id` BIGINT NOT NULL,
  `request_amount` DECIMAL(15,0) NOT NULL,
  `transfer_content` VARCHAR(50) NOT NULL COMMENT 'PR{YYMM}{Seq} {DealerCode}, letters/digits/space only (GBR-CM-28)',
  `note` VARCHAR(255) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'WAITING_EVIDENCE',
  `debt_at_creation` DECIMAL(15,0) NOT NULL COMMENT 'snapshot shown to the Sales',
  `evidence_submitted_at` DATETIME NULL,
  `evidence_submitted_by` BIGINT NULL,
  `actual_amount` DECIMAL(15,0) NULL,
  `received_date` DATE NULL,
  `bank_ref` VARCHAR(50) NULL,
  `created_by` BIGINT NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` BIGINT NULL,
  `decided_at` DATETIME NULL,
  `reject_reason` VARCHAR(255) NULL,
  `cancelled_at` DATETIME NULL,
  `confirmed_ref_key` VARCHAR(50) GENERATED ALWAYS AS (CASE WHEN `status` = 'CONFIRMED' THEN `bank_ref` END) STORED,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_payment_request_code` (`request_code`),
  UNIQUE KEY `uq_payment_request_transfer` (`transfer_content`),
  UNIQUE KEY `uq_payment_request_bank_ref` (`confirmed_ref_key`),
  KEY `idx_payment_request_dealer_status` (`dealer_id`, `status`),
  KEY `idx_payment_request_status_created` (`status`, `created_at`),
  CONSTRAINT `chk_payment_request_code_format` CHECK (`request_code` REGEXP '^PR-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_payment_request_transfer_format` CHECK (`transfer_content` REGEXP '^PR[0-9]{7,} [A-Za-z0-9]+$'),
  CONSTRAINT `chk_payment_request_amount` CHECK (`request_amount` > 0 AND (`actual_amount` IS NULL OR `actual_amount` > 0)),
  CONSTRAINT `chk_payment_request_status` CHECK (`status` IN ('WAITING_EVIDENCE', 'EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED', 'CANCELLED')),
  CONSTRAINT `chk_payment_request_evidence` CHECK (`status` IN ('WAITING_EVIDENCE', 'CANCELLED') OR `evidence_submitted_at` IS NOT NULL),
  CONSTRAINT `chk_payment_request_confirmed` CHECK (`status` <> 'CONFIRMED' OR (`actual_amount` IS NOT NULL AND `received_date` IS NOT NULL AND `bank_ref` IS NOT NULL AND `decided_by` IS NOT NULL AND `decided_at` IS NOT NULL)),
  CONSTRAINT `chk_payment_request_rejected` CHECK (`status` <> 'REJECTED' OR (`reject_reason` IS NOT NULL AND `decided_by` IS NOT NULL)),
  CONSTRAINT `chk_payment_request_four_eyes` CHECK (`decided_by` IS NULL OR `decided_by` <> `created_by`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Payment by bank transfer: created by Sales, evidence submitted, confirmed by the Accountant (UC-SL-07..10, UC-AC-08..10).';

CREATE TABLE `payment_allocation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `payment_request_id` BIGINT NOT NULL,
  `rx_order_id` BIGINT NOT NULL,
  `amount` DECIMAL(15,0) NOT NULL,
  `allocated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_payment_allocation` (`payment_request_id`, `rx_order_id`),
  KEY `idx_payment_allocation_order` (`rx_order_id`),
  CONSTRAINT `chk_payment_allocation_amount` CHECK (`amount` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Part of a confirmed payment allocated to a delivered order, oldest due date first (DR-17, GBR-AC-09).';


-- ---------------------------------------------------------------- C. LENS CATALOG, BLANKS & SERVICES

CREATE TABLE `brand` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_brand_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens and blank brand (lookup).';

CREATE TABLE `lens_design` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_design_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens design, e.g. Smart Thin (lookup).';

CREATE TABLE `vision_zone` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_vision_zone_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Vision zone / visual priority (lookup).';

CREATE TABLE `lens_material` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_material_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens material (lookup).';

CREATE TABLE `lens_color` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_color_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lens colour (lookup).';

CREATE TABLE `color_feature` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_color_feature_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Photochromic / polarised feature (lookup).';

CREATE TABLE `lens_type` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(10) NOT NULL,
  `name` VARCHAR(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_type_code` (`code`),
  UNIQUE KEY `uq_lens_type_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SV / BF / PAL (lookup).';

CREATE TABLE `refractive_index` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(30) NOT NULL,
  `index_value` DECIMAL(3,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_refractive_index_name` (`name`),
  CONSTRAINT `chk_refractive_index_value` CHECK (`index_value` BETWEEN 1.40 AND 2.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Index with its commercial name, e.g. 1.60 MR-8 (lookup).';

CREATE TABLE `coating` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  `has_ar_coat` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '0 = Coat One: stage 4 AR Coat not suggested',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_coating_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Coating of a lens product; has_ar_coat pre-selects stage 4 when the Lab Leader sets the order stages (GBR-LL-10).';

CREATE TABLE `catalog_import` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `import_type` VARCHAR(10) NOT NULL,
  `version_no` INT NOT NULL,
  `file_name` VARCHAR(255) NOT NULL,
  `row_count` INT NOT NULL DEFAULT 0,
  `rows_changed` INT NOT NULL DEFAULT 0,
  `is_current` TINYINT(1) NOT NULL DEFAULT 0,
  `imported_by` BIGINT NOT NULL,
  `imported_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `current_flag` TINYINT GENERATED ALWAYS AS (CASE WHEN `is_current` = 1 THEN 1 END) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_catalog_import_version` (`import_type`, `version_no`),
  UNIQUE KEY `uq_catalog_import_current` (`import_type`, `current_flag`),
  CONSTRAINT `chk_catalog_import_type` CHECK (`import_type` IN ('LENS', 'BLANK')),
  CONSTRAINT `chk_catalog_import_rows` CHECK (`row_count` >= 0 AND `rows_changed` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One imported version of the lens catalog (FILE-01) or the blank list and conversion table (FILE-05).';

CREATE TABLE `lens_product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `daisy_code` VARCHAR(30) NOT NULL,
  `name_daisy` VARCHAR(150) NOT NULL,
  `lw_code` VARCHAR(20) NULL COMMENT 'LensWare code from the catalog column ''Ten ghep LW'' (LW code 1 + 2 + 3, e.g. PV5UWW); read through order_item.lens_product_id when the Lab Leader enters the order in LensWare (not copied to the order)',
  `brand_id` BIGINT NOT NULL,
  `lens_type_id` BIGINT NOT NULL,
  `lens_design_id` BIGINT NOT NULL,
  `vision_zone_id` BIGINT NOT NULL,
  `refractive_index_id` BIGINT NOT NULL,
  `lens_material_id` BIGINT NOT NULL,
  `coating_id` BIGINT NOT NULL,
  `lens_color_id` BIGINT NULL,
  `color_feature_id` BIGINT NULL,
  `retail_price_pair` DECIMAL(15,0) NULL COMMENT 'VAT included',
  `retail_price_piece` DECIMAL(15,0) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `catalog_import_id` BIGINT NOT NULL,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_product_daisy_code` (`daisy_code`),
  CONSTRAINT `chk_lens_product_status` CHECK (`status` IN ('ACTIVE', 'HIDDEN', 'INACTIVE')),
  CONSTRAINT `chk_lens_product_price` CHECK ((`retail_price_pair` IS NULL OR `retail_price_pair` > 0) AND (`retail_price_piece` IS NULL OR `retail_price_piece` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Finished RX lens (SKU) that dealers can order; current prices live here, NULL price = ''x''.';

CREATE TABLE `blank` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `catalog_import_id` BIGINT NOT NULL,
  `blank_code` VARCHAR(30) NOT NULL,
  `brand_id` BIGINT NOT NULL,
  `refractive_index_id` BIGINT NOT NULL,
  `lens_material_id` BIGINT NOT NULL,
  `base` DECIMAL(4,2) NULL,
  `dia` SMALLINT NULL,
  `add_power` DECIMAL(4,2) NULL,
  `blank_type` VARCHAR(10) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_blank_version_code` (`catalog_import_id`, `blank_code`),
  KEY `idx_blank_code` (`blank_code`),
  CONSTRAINT `chk_blank_type` CHECK (`blank_type` IN ('SV', 'FT', 'RT', 'PAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Semi-finished blank of one import version (FILE-05, UC-SA-14).';

CREATE TABLE `lens_blank_conversion` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `catalog_import_id` BIGINT NOT NULL,
  `lens_product_id` BIGINT NOT NULL,
  `blank_id` BIGINT NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lens_blank_conversion` (`catalog_import_id`, `lens_product_id`, `blank_id`),
  KEY `idx_lbc_lens` (`lens_product_id`),
  KEY `idx_lbc_blank` (`blank_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Blanks a finished lens can be made from, per import version (GBR-SA-01).';

CREATE TABLE `technical_limit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `lens_type_id` BIGINT NOT NULL,
  `refractive_index_id` BIGINT NOT NULL,
  `lens_design_id` BIGINT NULL COMMENT 'NULL = all designs',
  `sph_min` DECIMAL(5,2) NOT NULL,
  `sph_max` DECIMAL(5,2) NOT NULL,
  `cyl_min` DECIMAL(5,2) NOT NULL,
  `cyl_max` DECIMAL(5,2) NOT NULL DEFAULT 0,
  `mcomp` DECIMAL(5,2) NOT NULL COMMENT '|SPH| + |CYL| <= mcomp',
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  `design_key` BIGINT GENERATED ALWAYS AS (COALESCE(`lens_design_id`, 0)) STORED,
  `active_key` TINYINT GENERATED ALWAYS AS (CASE WHEN `is_active` = 1 THEN 1 END) STORED,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_technical_limit_active` (`lens_type_id`, `refractive_index_id`, `design_key`, `active_key`),
  CONSTRAINT `chk_technical_limit_range` CHECK (`sph_min` <= `sph_max` AND `cyl_min` <= `cyl_max` AND `mcomp` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Producible range per lens type x index (V.3.1); design set only for Smart Thin rows (V5, UC-SA-09).';

CREATE TABLE `service_group` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_service_group_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Group of additional services (lookup).';

CREATE TABLE `additional_service` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `service_code` CHAR(6) NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `service_group_id` BIGINT NOT NULL,
  `retail_price` DECIMAL(15,0) NOT NULL,
  `price_unit` VARCHAR(10) NOT NULL DEFAULT 'PAIR',
  `is_mandatory_over_limit` TINYINT(1) NOT NULL DEFAULT 0,
  `note` VARCHAR(255) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `mandatory_flag` TINYINT GENERATED ALWAYS AS (CASE WHEN `is_mandatory_over_limit` = 1 AND `status` = 'ACTIVE' THEN 1 END) STORED,
  `created_by` BIGINT NULL,
  `updated_by` BIGINT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_additional_service_code` (`service_code`),
  UNIQUE KEY `uq_additional_service_name` (`name`),
  UNIQUE KEY `uq_additional_service_mandatory` (`mandatory_flag`),
  CONSTRAINT `chk_additional_service_code` CHECK (`service_code` REGEXP '^[0-9]{6}$'),
  CONSTRAINT `chk_additional_service_price` CHECK (`retail_price` > 0),
  CONSTRAINT `chk_additional_service_unit` CHECK (`price_unit` IN ('PAIR', 'PIECE')),
  CONSTRAINT `chk_additional_service_status` CHECK (`status` IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Additional service with its current price (UC-SA-10).';

CREATE TABLE `service_rule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `additional_service_id` BIGINT NOT NULL,
  `lens_type_id` BIGINT NULL COMMENT 'NULL = all lens types',
  `min_index_value` DECIMAL(3,2) NULL,
  `photochromic_allowed` TINYINT(1) NOT NULL DEFAULT 1,
  `tint_allowed` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Compatibility of a service; a service without rules fits all lenses (SC-08).';

CREATE TABLE `price_list` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `version_code` VARCHAR(20) NOT NULL,
  `effective_from` DATE NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  `published_by` BIGINT NULL,
  `published_at` DATETIME NULL,
  `created_by` BIGINT NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_price_list_version` (`version_code`),
  CONSTRAINT `chk_price_list_status` CHECK (`status` IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
  CONSTRAINT `chk_price_list_published` CHECK (`status` = 'DRAFT' OR (`published_by` IS NOT NULL AND `published_at` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Price list version; publishing copies its prices to lens_product / additional_service (UC-SA-07, UC-SA-08).';

CREATE TABLE `price_list_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `price_list_id` BIGINT NOT NULL,
  `lens_product_id` BIGINT NULL,
  `additional_service_id` BIGINT NULL,
  `retail_price_pair` DECIMAL(15,0) NULL,
  `retail_price_piece` DECIMAL(15,0) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_price_list_item_lens` (`price_list_id`, `lens_product_id`),
  UNIQUE KEY `uq_price_list_item_service` (`price_list_id`, `additional_service_id`),
  CONSTRAINT `chk_price_list_item_target` CHECK ((`lens_product_id` IS NULL) <> (`additional_service_id` IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Price of one lens product or one service in a version.';


-- ---------------------------------------------------------------- D. RX ORDER & DELIVERY

CREATE TABLE `order_status` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(30) NOT NULL,
  `name` VARCHAR(60) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_status_code` (`code`),
  UNIQUE KEY `uq_order_status_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 14 order statuses of Table 2.7.';

CREATE TABLE `rx_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_code` VARCHAR(70) NULL COMMENT 'NULL while Draft (GBR-CM-16)',
  `dealer_id` BIGINT NOT NULL,
  `branch_id` BIGINT NULL,
  `created_by` BIGINT NOT NULL COMMENT 'account that created the order (DR-02)',
  `order_source` VARCHAR(10) NOT NULL,
  `sales_employee_id` BIGINT NULL COMMENT 'Sales in charge at submission (snapshot, DR-02)',
  `store_staff_name` VARCHAR(100) NULL,
  `customer_name` VARCHAR(100) NULL,
  `customer_phone` VARCHAR(15) NULL,
  `order_status_id` BIGINT NOT NULL,
  `hold_credit` TINYINT(1) NOT NULL DEFAULT 0,
  `hold_discount` TINYINT(1) NOT NULL DEFAULT 0,
  `hold_reason` VARCHAR(500) NULL COMMENT 'reason for a discount above the maximum',
  `is_urgent` TINYINT(1) NOT NULL DEFAULT 0,
  `warranty_request_id` BIGINT NULL COMMENT 'set on a ''-BH'' chargeable or free warranty order',
  `requested_date` DATE NULL,
  `expected_date` DATE NULL,
  `expected_blank_date` DATE NULL COMMENT 'Waiting Blank',
  `discount_input` VARCHAR(10) NOT NULL DEFAULT 'PERCENT',
  `discount_pct` DECIMAL(5,2) NOT NULL DEFAULT 0,
  `retail_total` DECIMAL(15,0) NOT NULL DEFAULT 0 COMMENT 'snapshot at submission, VAT included (DR-06)',
  `discount_amount` DECIMAL(15,0) NOT NULL DEFAULT 0,
  `total_amount` DECIMAL(15,0) NOT NULL DEFAULT 0 COMMENT 'counted in dealer debt from the delivered date (GBR-AC-03)',
  `payment_term_days` SMALLINT NULL COMMENT 'frozen at the first delivery (GBR-AC-06)',
  `over_limit_flag` TINYINT(1) NOT NULL DEFAULT 0,
  `note` VARCHAR(500) NULL,
  `submitted_at` DATETIME NULL,
  `delivered_date` DATE NULL COMMENT 'first On Delivering date: debt starts here',
  `close_reason` VARCHAR(255) NULL COMMENT 'cancel / reject reason',
  `is_deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'deleted draft',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_rx_order_code` (`order_code`),
  UNIQUE KEY `uq_rx_order_warranty_request` (`warranty_request_id`),
  KEY `idx_rx_order_dealer_created` (`dealer_id`, `created_at`),
  KEY `idx_rx_order_status` (`order_status_id`, `submitted_at`),
  KEY `idx_rx_order_dealer_delivered` (`dealer_id`, `delivered_date`),
  KEY `idx_rx_order_sales` (`sales_employee_id`, `created_at`),
  CONSTRAINT `chk_rx_order_source` CHECK (`order_source` IN ('DEALER', 'BRANCH', 'SALES')),
  CONSTRAINT `chk_rx_order_discount` CHECK (`discount_pct` BETWEEN 0 AND 100),
  CONSTRAINT `chk_rx_order_discount_input` CHECK (`discount_input` IN ('PERCENT', 'AMOUNT')),
  CONSTRAINT `chk_rx_order_amounts` CHECK (`retail_total` >= 0 AND `total_amount` >= 0 AND `total_amount` <= `retail_total` AND `discount_amount` = `retail_total` - `total_amount`),
  CONSTRAINT `chk_rx_order_hold_discount` CHECK (`hold_discount` = 0 OR `hold_reason` IS NOT NULL),
  CONSTRAINT `chk_rx_order_code_submitted` CHECK ((`order_code` IS NULL) = (`submitted_at` IS NULL)),
  CONSTRAINT `chk_rx_order_payment_term` CHECK (`payment_term_days` IS NULL OR `payment_term_days` BETWEEN 1 AND 365)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RX order of a dealer or branch, placed by the dealer, the branch or the Sales.';

CREATE TABLE `order_status_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rx_order_id` BIGINT NOT NULL,
  `from_status_id` BIGINT NULL,
  `to_status_id` BIGINT NOT NULL,
  `changed_by` BIGINT NULL COMMENT 'NULL = system',
  `changed_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reason` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_order_status_history_order` (`rx_order_id`, `changed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Every status change of an order (DR-11).';

CREATE TABLE `order_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rx_order_id` BIGINT NOT NULL,
  `line_no` SMALLINT NOT NULL,
  `lens_product_id` BIGINT NOT NULL,
  `pair_type` VARCHAR(10) NOT NULL DEFAULT 'PAIR',
  `quantity` SMALLINT NOT NULL DEFAULT 1,
  `unit_price` DECIMAL(15,0) NOT NULL DEFAULT 0 COMMENT 'snapshot (DR-06)',
  `line_total` DECIMAL(15,0) NOT NULL DEFAULT 0,
  `corridor_mm` TINYINT NULL,
  `tint_type` VARCHAR(20) NULL,
  `tint_color` VARCHAR(50) NULL,
  `tint_density` TINYINT NULL COMMENT '%',
  `frame_type` VARCHAR(20) NULL,
  `frame_shape` VARCHAR(50) NULL,
  `frame_a` DECIMAL(4,1) NULL,
  `frame_b` DECIMAL(4,1) NULL,
  `frame_c` DECIMAL(4,1) NULL COMMENT 'bridge',
  `frame_d` DECIMAL(4,1) NULL COMMENT 'max diagonal',
  `bvd` DECIMAL(4,1) NULL,
  `pantoscopic_tilt` DECIMAL(4,1) NULL,
  `z_tilt` DECIMAL(4,1) NULL,
  `note` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_item_line` (`rx_order_id`, `line_no`),
  CONSTRAINT `chk_order_item_pair_type` CHECK (`pair_type` IN ('PAIR', 'SINGLE')),
  CONSTRAINT `chk_order_item_quantity` CHECK (`quantity` > 0),
  CONSTRAINT `chk_order_item_price` CHECK (`unit_price` >= 0 AND `line_total` >= 0),
  CONSTRAINT `chk_order_item_tint` CHECK (`tint_type` IS NULL OR `tint_type` IN ('SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO')),
  CONSTRAINT `chk_order_item_tint_density` CHECK (`tint_density` IS NULL OR `tint_density` BETWEEN 0 AND 100),
  CONSTRAINT `chk_order_item_frame` CHECK (`frame_type` IS NULL OR `frame_type` IN ('FULL_RIM', 'DRILLED', 'NYLON', 'SPORT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One lens line of an order (a pair or a single lens of one product).';

CREATE TABLE `order_eye` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_item_id` BIGINT NOT NULL,
  `side` CHAR(1) NOT NULL,
  `sph` DECIMAL(5,2) NOT NULL DEFAULT 0,
  `cyl` DECIMAL(5,2) NOT NULL DEFAULT 0,
  `axis` SMALLINT NULL,
  `add_power` DECIMAL(4,2) NULL,
  `pd_far` DECIMAL(4,1) NULL,
  `pd_near` DECIMAL(4,1) NULL,
  `decentration` DECIMAL(4,1) NULL,
  `fitting_height` DECIMAL(4,1) NULL,
  `prism` DECIMAL(4,2) NULL,
  `prism_base` VARCHAR(2) NULL,
  `base` DECIMAL(4,2) NULL,
  `dia` SMALLINT NULL,
  `over_limit` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_order_eye_item_side` (`order_item_id`, `side`),
  CONSTRAINT `chk_order_eye_side` CHECK (`side` IN ('R', 'L')),
  CONSTRAINT `chk_order_eye_step` CHECK (MOD(`sph` * 100, 25) = 0 AND MOD(`cyl` * 100, 25) = 0),
  CONSTRAINT `chk_order_eye_add` CHECK (`add_power` IS NULL OR (`add_power` >= 0 AND MOD(`add_power` * 100, 25) = 0)),
  CONSTRAINT `chk_order_eye_axis` CHECK (`axis` IS NULL OR `axis` BETWEEN 0 AND 180),
  CONSTRAINT `chk_order_eye_axis_cyl` CHECK (`cyl` <> 0 OR `axis` IS NULL),
  CONSTRAINT `chk_order_eye_pd` CHECK ((`pd_far` IS NULL OR MOD(`pd_far` * 10, 5) = 0) AND (`pd_near` IS NULL OR MOD(`pd_near` * 10, 5) = 0)),
  CONSTRAINT `chk_order_eye_prism` CHECK ((`prism` IS NULL) = (`prism_base` IS NULL) AND (`prism_base` IS NULL OR `prism_base` IN ('BI', 'BO', 'BU', 'BD')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Prescription of one eye (R or L) of an order item; OD/OS never used (DR-04, DR-05).';

CREATE TABLE `order_item_service` (
  `order_item_id` BIGINT NOT NULL,
  `additional_service_id` BIGINT NOT NULL,
  `quantity` SMALLINT NOT NULL DEFAULT 1,
  `unit_price` DECIMAL(15,0) NOT NULL,
  PRIMARY KEY (`order_item_id`, `additional_service_id`),
  CONSTRAINT `chk_order_item_service_values` CHECK (`quantity` > 0 AND `unit_price` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Additional service added to an order item with its price snapshot (DR-06).';

CREATE TABLE `recall_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rx_order_id` BIGINT NOT NULL,
  `reason` VARCHAR(255) NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  `requested_by` BIGINT NOT NULL,
  `requested_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `decided_by` BIGINT NULL,
  `decided_at` DATETIME NULL,
  `decision_note` VARCHAR(255) NULL,
  `pending_key` BIGINT GENERATED ALWAYS AS (CASE WHEN `status` = 'PENDING' THEN `rx_order_id` END) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_recall_request_pending` (`pending_key`),
  CONSTRAINT `chk_recall_request_status` CHECK (`status` IN ('PENDING', 'APPROVED', 'DECLINED')),
  CONSTRAINT `chk_recall_request_decision` CHECK (`status` = 'PENDING' OR (`decided_by` IS NOT NULL AND `decided_at` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Recall of an order before production, decided by CS/Lab (UC-DE-03, UC-CS-02).';

CREATE TABLE `reason_category` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_reason_category_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Standard reasons why an order cannot be produced (UC-LL-03).';

CREATE TABLE `cannot_produce_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rx_order_id` BIGINT NOT NULL,
  `order_item_id` BIGINT NULL,
  `reason_category_id` BIGINT NOT NULL,
  `explanation` VARCHAR(500) NOT NULL,
  `suggestion` VARCHAR(500) NULL,
  `created_by` BIGINT NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_cannot_produce_explanation` CHECK (CHAR_LENGTH(`explanation`) >= 20)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lab Leader''s report that an order or item cannot be produced; CS/Lab then rejects the order (UC-LL-03, UC-CS-12).';

CREATE TABLE `delivery` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `shipment_no` VARCHAR(20) NOT NULL,
  `delivery_method` VARCHAR(20) NOT NULL,
  `shipper_name` VARCHAR(100) NULL,
  `waybill_no` VARCHAR(50) NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ON_DELIVERING',
  `created_by` BIGINT NOT NULL,
  `shipped_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delivered_at` DATETIME NULL,
  `fail_reason` VARCHAR(255) NULL,
  `confirmed_by` BIGINT NULL,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_delivery_shipment_no` (`shipment_no`),
  CONSTRAINT `chk_delivery_shipment_format` CHECK (`shipment_no` REGEXP '^SH-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_delivery_status` CHECK (`status` IN ('ON_DELIVERING', 'SUCCESS', 'FAILED')),
  CONSTRAINT `chk_delivery_result` CHECK ((`status` <> 'SUCCESS' OR `delivered_at` IS NOT NULL) AND (`status` <> 'FAILED' OR `fail_reason` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One shipment of complete pairs (DR-13, DR-14, UC-CS-03, UC-CS-08).';

CREATE TABLE `delivery_item` (
  `delivery_id` BIGINT NOT NULL,
  `order_item_id` BIGINT NOT NULL,
  `pair_qty` SMALLINT NOT NULL DEFAULT 1,
  PRIMARY KEY (`delivery_id`, `order_item_id`),
  CONSTRAINT `chk_delivery_item_qty` CHECK (`pair_qty` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Pairs of an order item included in a shipment.';


-- ---------------------------------------------------------------- E. PRODUCTION & QC

CREATE TABLE `production_stage` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `stage_no` TINYINT NOT NULL,
  `name` VARCHAR(60) NOT NULL,
  `is_batch` TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'stages 3, 4: one worker starts and completes the batch (GBR-WK-01)',
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_stage_no` (`stage_no`),
  CONSTRAINT `chk_production_stage_no` CHECK (`stage_no` BETWEEN 1 AND 8)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 8 production stages; seeded, only steps and flags are edited (GBR-SA-07).';

CREATE TABLE `production_step` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `stage_id` BIGINT NOT NULL,
  `seq` TINYINT NOT NULL,
  `name` VARCHAR(60) NOT NULL,
  `std_minutes` SMALLINT NULL,
  `is_qc_step` TINYINT(1) NOT NULL DEFAULT 0,
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_step_seq` (`stage_id`, `seq`),
  UNIQUE KEY `uq_production_step_name` (`stage_id`, `name`),
  CONSTRAINT `chk_production_step_minutes` CHECK (`std_minutes` IS NULL OR `std_minutes` BETWEEN 1 AND 600)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Steps of a stage with standard minutes (UC-SA-15).';

CREATE TABLE `rx_order_stage` (
  `rx_order_id` BIGINT NOT NULL,
  `stage_id` BIGINT NOT NULL,
  `set_by` BIGINT NOT NULL,
  `set_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`rx_order_id`, `stage_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Stages set by the Lab Leader for an order after accepting it (UC-LL-01, GBR-LL-10); every JOB of the order follows them in stage_no order. Stages 1, 2, 3 and 5 are required, stage 4 AR Coat is optional (checked by the server).';

CREATE TABLE `production_job` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_item_id` BIGINT NOT NULL,
  `job_no` VARCHAR(20) NOT NULL COMMENT 'JOB number generated by LensWare from the LW code and the prescription; shared by both lenses of the order item',
  `attempt_no` TINYINT NOT NULL DEFAULT 1,
  `attempt_type` VARCHAR(20) NOT NULL DEFAULT 'ORIGINAL',
  `parent_job_id` BIGINT NULL COMMENT 'job this attempt remakes',
  `warranty_request_id` BIGINT NULL,
  `job_active` TINYINT(1) NOT NULL DEFAULT 1,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `approved_by` BIGINT NOT NULL,
  `approved_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `active_job_key` VARCHAR(20) GENERATED ALWAYS AS (CASE WHEN `job_active` = 1 THEN `job_no` END) STORED,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_production_job_attempt` (`order_item_id`, `attempt_no`),
  UNIQUE KEY `uq_production_job_active_no` (`active_job_key`),
  UNIQUE KEY `uq_production_job_warranty` (`warranty_request_id`),
  KEY `idx_production_job_no` (`job_no`),
  CONSTRAINT `chk_production_job_type` CHECK (`attempt_type` IN ('ORIGINAL', 'REMAKE', 'WARRANTY_REMAKE')),
  CONSTRAINT `chk_production_job_status` CHECK (`status` IN ('ACTIVE', 'COMPLETED', 'STOPPED')),
  CONSTRAINT `chk_production_job_parent` CHECK (`attempt_type` = 'ORIGINAL' OR `parent_job_id` IS NOT NULL OR `warranty_request_id` IS NOT NULL),
  CONSTRAINT `chk_production_job_warranty` CHECK (`attempt_type` <> 'WARRANTY_REMAKE' OR `warranty_request_id` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One production attempt of an order item under a LensWare JOB: original, remake or warranty remake.';

CREATE TABLE `job_lens` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `production_job_id` BIGINT NOT NULL,
  `order_eye_id` BIGINT NOT NULL,
  `blank_id` BIGINT NOT NULL,
  `lens_status` VARCHAR(20) NOT NULL DEFAULT 'IN_PRODUCTION',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_job_lens` (`production_job_id`, `order_eye_id`),
  CONSTRAINT `chk_job_lens_status` CHECK (`lens_status` IN ('IN_PRODUCTION', 'PASS_1', 'FAIL_1', 'PASS_2', 'FAIL_2', 'WAITING_DISPOSITION', 'REWORK', 'REMADE', 'REJECTED', 'READY_TO_DELIVERY', 'DELIVERED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One lens (eye) produced in a job, with the blank used and its item status.';

CREATE TABLE `coating_batch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `batch_code` VARCHAR(20) NOT NULL,
  `stage_id` BIGINT NOT NULL,
  `worker_id` BIGINT NOT NULL,
  `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `completed_at` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_coating_batch_code` (`batch_code`),
  CONSTRAINT `chk_coating_batch_code_format` CHECK (`batch_code` REGEXP '^(HC|AR)-[0-9]{6}-[0-9]{2,}$'),
  CONSTRAINT `chk_coating_batch_time` CHECK (`completed_at` IS NULL OR `completed_at` >= `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Group of jobs coated together at stage 3 or 4, started and completed by one worker (GBR-WK-01).';

CREATE TABLE `stage_execution` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `production_job_id` BIGINT NOT NULL,
  `stage_id` BIGINT NOT NULL,
  `seq` TINYINT NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
  `is_rework` TINYINT(1) NOT NULL DEFAULT 0,
  `worker_id` BIGINT NULL,
  `coating_batch_id` BIGINT NULL,
  `started_at` DATETIME NULL,
  `completed_at` DATETIME NULL,
  `ng_qty` TINYINT NOT NULL DEFAULT 0,
  `stop_reason` VARCHAR(255) NULL,
  `is_flagged` TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'finished faster than the ratio x standard time',
  PRIMARY KEY (`id`),
  KEY `idx_stage_execution_job` (`production_job_id`, `seq`),
  KEY `idx_stage_execution_worker` (`worker_id`, `completed_at`),
  CONSTRAINT `chk_stage_execution_status` CHECK (`status` IN ('NOT_STARTED', 'IN_PROCESS', 'FINISHED', 'STOPPED')),
  CONSTRAINT `chk_stage_execution_started` CHECK (`status` = 'NOT_STARTED' OR (`worker_id` IS NOT NULL AND `started_at` IS NOT NULL)),
  CONSTRAINT `chk_stage_execution_finished` CHECK (`status` <> 'FINISHED' OR `completed_at` IS NOT NULL),
  CONSTRAINT `chk_stage_execution_time` CHECK (`completed_at` IS NULL OR `completed_at` >= `started_at`),
  CONSTRAINT `chk_stage_execution_ng` CHECK (`ng_qty` BETWEEN 0 AND 2)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One execution of a stage of a job by one worker (DR-11, Table 2.9); a rework is a new row.';

CREATE TABLE `qc_inspection` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `job_lens_id` BIGINT NOT NULL,
  `checkpoint` CHAR(3) NOT NULL,
  `result` VARCHAR(10) NOT NULL,
  `measured_sph` DECIMAL(5,2) NULL,
  `measured_cyl` DECIMAL(5,2) NULL,
  `measured_axis` SMALLINT NULL,
  `remarks` VARCHAR(500) NULL,
  `inspected_by` BIGINT NOT NULL,
  `inspected_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_qc_inspection_inspector` (`inspected_by`, `inspected_at`),
  CONSTRAINT `chk_qc_inspection_checkpoint` CHECK (`checkpoint` IN ('QC1', 'QC2')),
  CONSTRAINT `chk_qc_inspection_result` CHECK (`result` IN ('PASS', 'FAIL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='One QC1 or QC2 inspection of a lens (UC-QC-01, UC-QC-02); never overwritten.';

CREATE TABLE `defect_group` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(10) NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_defect_group_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='The 8 defect groups of the factory''s defect report (GBR-QC-11); seeded, only renamed.';

CREATE TABLE `defect_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(10) NOT NULL,
  `defect_group_id` BIGINT NOT NULL,
  `name` VARCHAR(150) NOT NULL,
  `is_active` TINYINT(1) NOT NULL DEFAULT 1,
  `updated_by` BIGINT NULL,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_defect_code` (`code`),
  CONSTRAINT `chk_defect_code_format` CHECK (`code` REGEXP '^[A-Za-z0-9-]{1,10}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Defect code within a group (UC-SA-16, GBR-SA-08); used codes are deactivated, never deleted.';

CREATE TABLE `defect_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `production_job_id` BIGINT NOT NULL,
  `qc_inspection_id` BIGINT NULL,
  `source` VARCHAR(10) NOT NULL,
  `eye` VARCHAR(4) NOT NULL,
  `qc_recommendation` VARCHAR(20) NULL,
  `defect_code_id` BIGINT NOT NULL,
  `description` VARCHAR(500) NULL,
  `responsible_stage_id` BIGINT NOT NULL,
  `responsible_worker_id` BIGINT NULL,
  `reported_by` BIGINT NOT NULL,
  `reported_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_defect_report_time` (`reported_at`),
  CONSTRAINT `chk_defect_report_eye` CHECK (`eye` IN ('R', 'L', 'BOTH')),
  CONSTRAINT `chk_defect_report_source` CHECK (`source` IN ('QC', 'WORKER')),
  CONSTRAINT `chk_defect_report_qc` CHECK (`source` <> 'QC' OR `qc_inspection_id` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Defect of a job reported by QC or a worker, with the affected eye (R/L/BOTH), responsible stage and worker (UC-QC-02, UC-WK-03, GBR-QC-07).';

CREATE TABLE `lab_disposition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `defect_report_id` BIGINT NOT NULL,
  `decision` VARCHAR(10) NOT NULL,
  `return_stage_id` BIGINT NULL,
  `remake_job_id` BIGINT NULL,
  `reason` VARCHAR(255) NULL,
  `dealer_confirmed_at` DATETIME NULL COMMENT 'CS/Lab confirmed the dealer accepts the new delivery date',
  `dealer_confirm_note` VARCHAR(255) NULL,
  `decided_by` BIGINT NOT NULL,
  `decided_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_lab_disposition_report` (`defect_report_id`),
  UNIQUE KEY `uq_lab_disposition_remake_job` (`remake_job_id`),
  CONSTRAINT `chk_lab_disposition_decision` CHECK (`decision` IN ('REWORK', 'REMAKE', 'REJECTED')),
  CONSTRAINT `chk_lab_disposition_rework` CHECK (`decision` <> 'REWORK' OR `return_stage_id` IS NOT NULL),
  CONSTRAINT `chk_lab_disposition_rejected` CHECK (`decision` <> 'REJECTED' OR `reason` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Lab Leader''s decision on a defect report: Rework, Remake or Rejected (Table 2.11, UC-LL-08).';


-- ---------------------------------------------------------------- F. WARRANTY

CREATE TABLE `warranty_ticket` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `ticket_code` VARCHAR(20) NOT NULL,
  `rx_order_id` BIGINT NOT NULL,
  `source` VARCHAR(10) NOT NULL DEFAULT 'AUTO',
  `created_by` BIGINT NULL COMMENT 'NULL = system',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_warranty_ticket_code` (`ticket_code`),
  UNIQUE KEY `uq_warranty_ticket_order` (`rx_order_id`),
  CONSTRAINT `chk_warranty_ticket_code_format` CHECK (`ticket_code` REGEXP '^WT-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_warranty_ticket_source` CHECK (`source` IN ('AUTO', 'MANUAL')),
  CONSTRAINT `chk_warranty_ticket_manual` CHECK (`source` = 'AUTO' OR `created_by` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Warranty record of a delivered order, created at Success Delivery or by CS/Lab (UC-CS-03, UC-CS-04); end date = delivered date + 12 months, not stored.';

CREATE TABLE `warranty_request` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `request_code` VARCHAR(20) NOT NULL,
  `order_item_id` BIGINT NOT NULL,
  `eye` VARCHAR(4) NOT NULL,
  `defect_group_id` BIGINT NOT NULL,
  `description` VARCHAR(500) NOT NULL,
  `old_lens_status` VARCHAR(20) NOT NULL DEFAULT 'NOT_SENT',
  `request_status` VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
  `processing_status` VARCHAR(20) NULL,
  `warranty_result` VARCHAR(20) NULL,
  `cs_reject_reason` VARCHAR(255) NULL,
  `qc_conclusion` VARCHAR(500) NULL,
  `fault_attribution` VARCHAR(20) NULL,
  `agreed_with_lab_leader` TINYINT(1) NOT NULL DEFAULT 0,
  `qc_by` BIGINT NULL,
  `qc_at` DATETIME NULL,
  `price_type` VARCHAR(15) NULL,
  `price_per_eye` DECIMAL(15,0) NULL,
  `dealer_agreed_at` DATETIME NULL,
  `requested_by` BIGINT NOT NULL,
  `requested_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `received_by` BIGINT NULL,
  `received_at` DATETIME NULL,
  `released_by` BIGINT NULL,
  `released_at` DATETIME NULL,
  `closed_at` DATETIME NULL,
  `close_reason` VARCHAR(255) NULL,
  `open_key` VARCHAR(30) GENERATED ALWAYS AS (CASE WHEN `request_status` IN ('SUBMITTED', 'ACCEPTED') AND (`processing_status` IS NULL OR `processing_status` <> 'CLOSED') THEN CONCAT(`order_item_id`, ':', `eye`) END) STORED,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_warranty_request_code` (`request_code`),
  UNIQUE KEY `uq_warranty_request_open` (`open_key`),
  KEY `idx_warranty_request_status` (`request_status`, `processing_status`),
  CONSTRAINT `chk_warranty_request_code_format` CHECK (`request_code` REGEXP '^WR-[0-9]{4}-[0-9]{3,}$'),
  CONSTRAINT `chk_warranty_request_eye` CHECK (`eye` IN ('R', 'L', 'BOTH')),
  CONSTRAINT `chk_warranty_request_old_lens` CHECK (`old_lens_status` IN ('NOT_SENT', 'WILL_BE_SENT', 'WAITING_RETURN', 'SENT_BACK', 'RECEIVED_AT_LAB')),
  CONSTRAINT `chk_warranty_request_status` CHECK (`request_status` IN ('SUBMITTED', 'CANCELLED', 'REJECTED_BY_CS', 'ACCEPTED')),
  CONSTRAINT `chk_warranty_request_processing` CHECK (`processing_status` IS NULL OR `processing_status` IN ('AWAITING_QC', 'APPROVED_FREE', 'CHARGEABLE', 'REJECTED', 'IN_PRODUCTION', 'CLOSED')),
  CONSTRAINT `chk_warranty_request_processing_accepted` CHECK ((`request_status` = 'ACCEPTED') = (`processing_status` IS NOT NULL)),
  CONSTRAINT `chk_warranty_request_result` CHECK (`warranty_result` IS NULL OR `warranty_result` IN ('FREE', 'CHARGEABLE', 'REJECTED')),
  CONSTRAINT `chk_warranty_request_cs_reject` CHECK (`request_status` <> 'REJECTED_BY_CS' OR `cs_reject_reason` IS NOT NULL),
  CONSTRAINT `chk_warranty_request_qc` CHECK (`processing_status` IS NULL OR `processing_status` = 'AWAITING_QC' OR (`warranty_result` IS NOT NULL AND `qc_by` IS NOT NULL AND `qc_at` IS NOT NULL)),
  CONSTRAINT `chk_warranty_request_price` CHECK (`price_type` IS NULL OR (`price_type` IN ('STANDARD', 'PREFERENTIAL') AND `price_per_eye` > 0)),
  CONSTRAINT `chk_warranty_request_released` CHECK (`processing_status` IS NULL OR `processing_status` <> 'IN_PRODUCTION' OR (`released_by` IS NOT NULL AND `released_at` IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Claim on a lens of a delivered order (Table 2.12): RequestStatus + ProcessingStatus.';


-- ---------------------------------------------------------------- H. COMMON

CREATE TABLE `code_sequence` (
  `code_type` VARCHAR(10) NOT NULL COMMENT 'ORDER, CR, AP, PR, WT, WR, SH, HC, AR',
  `period` VARCHAR(6) NOT NULL COMMENT 'YYMM (Vietnam time); YYMMDD for coating batches HC, AR',
  `last_seq` INT NOT NULL DEFAULT 0,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`code_type`, `period`),
  CONSTRAINT `chk_code_sequence_type` CHECK (`code_type` IN ('ORDER', 'CR', 'AP', 'PR', 'WT', 'WR', 'SH', 'HC', 'AR')),
  CONSTRAINT `chk_code_sequence_period` CHECK (`period` REGEXP '^[0-9]{4}([0-9]{2})?$' AND (CHAR_LENGTH(`period`) = 6) = (`code_type` IN ('HC', 'AR'))),
  CONSTRAINT `chk_code_sequence_seq` CHECK (`last_seq` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Counters for business codes: order code per month (GBR-CM-16) and other codes per month or per day (GBR-CM-28). Incremented atomically with INSERT ... ON DUPLICATE KEY UPDATE last_seq = LAST_INSERT_ID(last_seq + 1).';

CREATE TABLE `attachment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `file_url` VARCHAR(500) NOT NULL,
  `file_name` VARCHAR(255) NOT NULL,
  `mime_type` VARCHAR(50) NULL,
  `file_size` INT NULL,
  `delivery_id` BIGINT NULL,
  `defect_report_id` BIGINT NULL,
  `warranty_request_id` BIGINT NULL,
  `payment_request_id` BIGINT NULL,
  `uploaded_by` BIGINT NOT NULL,
  `uploaded_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_attachment_owner` CHECK (((`delivery_id` IS NOT NULL) + (`defect_report_id` IS NOT NULL) + (`warranty_request_id` IS NOT NULL) + (`payment_request_id` IS NOT NULL)) = 1),
  CONSTRAINT `chk_attachment_size` CHECK (`file_size` IS NULL OR `file_size` <= 10485760)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='File uploaded as proof or evidence; owned by exactly one record.';

CREATE TABLE `system_parameter` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `param_key` VARCHAR(60) NOT NULL,
  `param_value` VARCHAR(255) NOT NULL,
  `value_type` VARCHAR(10) NOT NULL DEFAULT 'INT',
  `min_value` VARCHAR(30) NULL,
  `max_value` VARCHAR(30) NULL,
  `unit` VARCHAR(10) NULL,
  `description` VARCHAR(255) NULL,
  `updated_by` BIGINT NULL,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `version` INT NOT NULL DEFAULT 0 COMMENT 'optimistic lock (JPA @Version)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_system_parameter_key` (`param_key`),
  CONSTRAINT `chk_system_parameter_type` CHECK (`value_type` IN ('INT', 'DECIMAL', 'STRING', 'BOOLEAN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Configurable value used by the business rules (DR-26, UC-SA-13, GBR-SA-06).';


-- ---------------------------------------------------------------- T. TECHNICAL (not in the business ERD)

CREATE TABLE `refresh_token` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `token_hash` VARCHAR(255) NOT NULL,
  `expires_at` DATETIME NOT NULL,
  `revoked_at` DATETIME NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_refresh_token_hash` (`token_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Refresh token of a web session; revoked on logout or lock (GBR-AU-01).';

CREATE TABLE `auth_event` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NULL,
  `login_name` VARCHAR(50) NULL,
  `event_type` VARCHAR(30) NOT NULL,
  `detail` VARCHAR(500) NULL,
  `ip_address` VARCHAR(45) NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_auth_event_user_time` (`user_id`, `created_at`),
  CONSTRAINT `chk_auth_event_type` CHECK (`event_type` IN ('LOGIN_SUCCESS', 'LOGIN_FAILED', 'ACCOUNT_LOCKED', 'PASSWORD_CHANGED', 'PASSWORD_RESET', 'PIN_RESET', 'EXPORT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Sign-in, lock, password and export events (append-only log; no FK on purpose).';

CREATE TABLE `audit_revision` (
  `id` INT NOT NULL AUTO_INCREMENT,
  `timestamp` BIGINT NOT NULL COMMENT 'epoch millis',
  `user_id` BIGINT NULL,
  `reason` VARCHAR(500) NULL,
  `ip_address` VARCHAR(45) NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Hibernate Envers revision (one per business transaction); *_AUD tables are generated by Envers.';

CREATE TABLE `audit_revision_entity` (
  `rev` INT NOT NULL,
  `entity_name` VARCHAR(255) NOT NULL,
  PRIMARY KEY (`rev`, `entity_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Entities changed in an Envers revision.';


-- ---------------------------------------------------------------- FOREIGN KEYS (ON DELETE RESTRICT: soft delete only, DR-08)
ALTER TABLE `user_account` ADD CONSTRAINT `fk_user_account_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `user_account` ADD CONSTRAINT `fk_user_account_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `user_role` ADD CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`);
ALTER TABLE `user_role` ADD CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`);
ALTER TABLE `user_role` ADD CONSTRAINT `fk_user_role_assigned_by` FOREIGN KEY (`assigned_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `role_permission` ADD CONSTRAINT `fk_role_permission_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`id`);
ALTER TABLE `role_permission` ADD CONSTRAINT `fk_role_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `permission` (`id`);
ALTER TABLE `employee` ADD CONSTRAINT `fk_employee_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`);
ALTER TABLE `employee` ADD CONSTRAINT `fk_employee_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `employee` ADD CONSTRAINT `fk_employee_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `dealer` ADD CONSTRAINT `fk_dealer_head_office_user` FOREIGN KEY (`head_office_user_id`) REFERENCES `user_account` (`id`);
ALTER TABLE `dealer` ADD CONSTRAINT `fk_dealer_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `dealer` ADD CONSTRAINT `fk_dealer_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `branch` ADD CONSTRAINT `fk_branch_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `branch` ADD CONSTRAINT `fk_branch_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`);
ALTER TABLE `branch` ADD CONSTRAINT `fk_branch_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `branch` ADD CONSTRAINT `fk_branch_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `sales_assignment` ADD CONSTRAINT `fk_sales_assignment_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `sales_assignment` ADD CONSTRAINT `fk_sales_assignment_sales_employee` FOREIGN KEY (`sales_employee_id`) REFERENCES `employee` (`id`);
ALTER TABLE `sales_assignment` ADD CONSTRAINT `fk_sales_assignment_assigned_by` FOREIGN KEY (`assigned_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `credit_request` ADD CONSTRAINT `fk_credit_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `credit_request` ADD CONSTRAINT `fk_credit_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `credit_request` ADD CONSTRAINT `fk_credit_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `credit_request` ADD CONSTRAINT `fk_credit_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `approval_request` ADD CONSTRAINT `fk_approval_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `approval_request` ADD CONSTRAINT `fk_approval_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `approval_request` ADD CONSTRAINT `fk_approval_request_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`);
ALTER TABLE `approval_request` ADD CONSTRAINT `fk_approval_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `approval_request` ADD CONSTRAINT `fk_approval_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `payment_request` ADD CONSTRAINT `fk_payment_request_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `payment_request` ADD CONSTRAINT `fk_payment_request_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `payment_request` ADD CONSTRAINT `fk_payment_request_evidence_submitted_by` FOREIGN KEY (`evidence_submitted_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `payment_request` ADD CONSTRAINT `fk_payment_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `payment_allocation` ADD CONSTRAINT `fk_payment_allocation_payment_request` FOREIGN KEY (`payment_request_id`) REFERENCES `payment_request` (`id`);
ALTER TABLE `payment_allocation` ADD CONSTRAINT `fk_payment_allocation_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `catalog_import` ADD CONSTRAINT `fk_catalog_import_imported_by` FOREIGN KEY (`imported_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_brand` FOREIGN KEY (`brand_id`) REFERENCES `brand` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_lens_design` FOREIGN KEY (`lens_design_id`) REFERENCES `lens_design` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_vision_zone` FOREIGN KEY (`vision_zone_id`) REFERENCES `vision_zone` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_lens_material` FOREIGN KEY (`lens_material_id`) REFERENCES `lens_material` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_coating` FOREIGN KEY (`coating_id`) REFERENCES `coating` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_lens_color` FOREIGN KEY (`lens_color_id`) REFERENCES `lens_color` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_color_feature` FOREIGN KEY (`color_feature_id`) REFERENCES `color_feature` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `lens_product` ADD CONSTRAINT `fk_lens_product_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `blank` ADD CONSTRAINT `fk_blank_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`);
ALTER TABLE `blank` ADD CONSTRAINT `fk_blank_brand` FOREIGN KEY (`brand_id`) REFERENCES `brand` (`id`);
ALTER TABLE `blank` ADD CONSTRAINT `fk_blank_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`);
ALTER TABLE `blank` ADD CONSTRAINT `fk_blank_lens_material` FOREIGN KEY (`lens_material_id`) REFERENCES `lens_material` (`id`);
ALTER TABLE `lens_blank_conversion` ADD CONSTRAINT `fk_lens_blank_conversion_catalog_import` FOREIGN KEY (`catalog_import_id`) REFERENCES `catalog_import` (`id`);
ALTER TABLE `lens_blank_conversion` ADD CONSTRAINT `fk_lens_blank_conversion_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`);
ALTER TABLE `lens_blank_conversion` ADD CONSTRAINT `fk_lens_blank_conversion_blank` FOREIGN KEY (`blank_id`) REFERENCES `blank` (`id`);
ALTER TABLE `technical_limit` ADD CONSTRAINT `fk_technical_limit_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`);
ALTER TABLE `technical_limit` ADD CONSTRAINT `fk_technical_limit_refractive_index` FOREIGN KEY (`refractive_index_id`) REFERENCES `refractive_index` (`id`);
ALTER TABLE `technical_limit` ADD CONSTRAINT `fk_technical_limit_lens_design` FOREIGN KEY (`lens_design_id`) REFERENCES `lens_design` (`id`);
ALTER TABLE `technical_limit` ADD CONSTRAINT `fk_technical_limit_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `additional_service` ADD CONSTRAINT `fk_additional_service_service_group` FOREIGN KEY (`service_group_id`) REFERENCES `service_group` (`id`);
ALTER TABLE `additional_service` ADD CONSTRAINT `fk_additional_service_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `additional_service` ADD CONSTRAINT `fk_additional_service_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `service_rule` ADD CONSTRAINT `fk_service_rule_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`);
ALTER TABLE `service_rule` ADD CONSTRAINT `fk_service_rule_lens_type` FOREIGN KEY (`lens_type_id`) REFERENCES `lens_type` (`id`);
ALTER TABLE `price_list` ADD CONSTRAINT `fk_price_list_published_by` FOREIGN KEY (`published_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `price_list` ADD CONSTRAINT `fk_price_list_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `price_list_item` ADD CONSTRAINT `fk_price_list_item_price_list` FOREIGN KEY (`price_list_id`) REFERENCES `price_list` (`id`);
ALTER TABLE `price_list_item` ADD CONSTRAINT `fk_price_list_item_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`);
ALTER TABLE `price_list_item` ADD CONSTRAINT `fk_price_list_item_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_dealer` FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_branch` FOREIGN KEY (`branch_id`, `dealer_id`) REFERENCES `branch` (`id`, `dealer_id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_sales_employee` FOREIGN KEY (`sales_employee_id`) REFERENCES `employee` (`id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_order_status` FOREIGN KEY (`order_status_id`) REFERENCES `order_status` (`id`);
ALTER TABLE `rx_order` ADD CONSTRAINT `fk_rx_order_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`);
ALTER TABLE `order_status_history` ADD CONSTRAINT `fk_order_status_history_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `order_status_history` ADD CONSTRAINT `fk_order_status_history_from_status` FOREIGN KEY (`from_status_id`) REFERENCES `order_status` (`id`);
ALTER TABLE `order_status_history` ADD CONSTRAINT `fk_order_status_history_to_status` FOREIGN KEY (`to_status_id`) REFERENCES `order_status` (`id`);
ALTER TABLE `order_status_history` ADD CONSTRAINT `fk_order_status_history_changed_by` FOREIGN KEY (`changed_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `order_item` ADD CONSTRAINT `fk_order_item_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `order_item` ADD CONSTRAINT `fk_order_item_lens_product` FOREIGN KEY (`lens_product_id`) REFERENCES `lens_product` (`id`);
ALTER TABLE `order_eye` ADD CONSTRAINT `fk_order_eye_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `order_item_service` ADD CONSTRAINT `fk_order_item_service_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `order_item_service` ADD CONSTRAINT `fk_order_item_service_additional_service` FOREIGN KEY (`additional_service_id`) REFERENCES `additional_service` (`id`);
ALTER TABLE `recall_request` ADD CONSTRAINT `fk_recall_request_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `recall_request` ADD CONSTRAINT `fk_recall_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `recall_request` ADD CONSTRAINT `fk_recall_request_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `cannot_produce_report` ADD CONSTRAINT `fk_cannot_produce_report_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `cannot_produce_report` ADD CONSTRAINT `fk_cannot_produce_report_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `cannot_produce_report` ADD CONSTRAINT `fk_cannot_produce_report_reason_category` FOREIGN KEY (`reason_category_id`) REFERENCES `reason_category` (`id`);
ALTER TABLE `cannot_produce_report` ADD CONSTRAINT `fk_cannot_produce_report_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `delivery` ADD CONSTRAINT `fk_delivery_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `delivery` ADD CONSTRAINT `fk_delivery_confirmed_by` FOREIGN KEY (`confirmed_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `delivery_item` ADD CONSTRAINT `fk_delivery_item_delivery` FOREIGN KEY (`delivery_id`) REFERENCES `delivery` (`id`);
ALTER TABLE `delivery_item` ADD CONSTRAINT `fk_delivery_item_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `production_step` ADD CONSTRAINT `fk_production_step_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `rx_order_stage` ADD CONSTRAINT `fk_rx_order_stage_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `rx_order_stage` ADD CONSTRAINT `fk_rx_order_stage_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `rx_order_stage` ADD CONSTRAINT `fk_rx_order_stage_set_by` FOREIGN KEY (`set_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `production_job` ADD CONSTRAINT `fk_production_job_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `production_job` ADD CONSTRAINT `fk_production_job_parent_job` FOREIGN KEY (`parent_job_id`) REFERENCES `production_job` (`id`);
ALTER TABLE `production_job` ADD CONSTRAINT `fk_production_job_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`);
ALTER TABLE `production_job` ADD CONSTRAINT `fk_production_job_approved_by` FOREIGN KEY (`approved_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `job_lens` ADD CONSTRAINT `fk_job_lens_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`);
ALTER TABLE `job_lens` ADD CONSTRAINT `fk_job_lens_order_eye` FOREIGN KEY (`order_eye_id`) REFERENCES `order_eye` (`id`);
ALTER TABLE `job_lens` ADD CONSTRAINT `fk_job_lens_blank` FOREIGN KEY (`blank_id`) REFERENCES `blank` (`id`);
ALTER TABLE `coating_batch` ADD CONSTRAINT `fk_coating_batch_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `coating_batch` ADD CONSTRAINT `fk_coating_batch_worker` FOREIGN KEY (`worker_id`) REFERENCES `employee` (`id`);
ALTER TABLE `stage_execution` ADD CONSTRAINT `fk_stage_execution_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`);
ALTER TABLE `stage_execution` ADD CONSTRAINT `fk_stage_execution_stage` FOREIGN KEY (`stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `stage_execution` ADD CONSTRAINT `fk_stage_execution_worker` FOREIGN KEY (`worker_id`) REFERENCES `employee` (`id`);
ALTER TABLE `stage_execution` ADD CONSTRAINT `fk_stage_execution_coating_batch` FOREIGN KEY (`coating_batch_id`) REFERENCES `coating_batch` (`id`);
ALTER TABLE `qc_inspection` ADD CONSTRAINT `fk_qc_inspection_job_lens` FOREIGN KEY (`job_lens_id`) REFERENCES `job_lens` (`id`);
ALTER TABLE `qc_inspection` ADD CONSTRAINT `fk_qc_inspection_inspected_by` FOREIGN KEY (`inspected_by`) REFERENCES `employee` (`id`);
ALTER TABLE `defect_code` ADD CONSTRAINT `fk_defect_code_defect_group` FOREIGN KEY (`defect_group_id`) REFERENCES `defect_group` (`id`);
ALTER TABLE `defect_code` ADD CONSTRAINT `fk_defect_code_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_qc_inspection` FOREIGN KEY (`qc_inspection_id`) REFERENCES `qc_inspection` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_defect_code` FOREIGN KEY (`defect_code_id`) REFERENCES `defect_code` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_responsible_stage` FOREIGN KEY (`responsible_stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_responsible_worker` FOREIGN KEY (`responsible_worker_id`) REFERENCES `employee` (`id`);
ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_reported_by` FOREIGN KEY (`reported_by`) REFERENCES `employee` (`id`);
ALTER TABLE `lab_disposition` ADD CONSTRAINT `fk_lab_disposition_defect_report` FOREIGN KEY (`defect_report_id`) REFERENCES `defect_report` (`id`);
ALTER TABLE `lab_disposition` ADD CONSTRAINT `fk_lab_disposition_return_stage` FOREIGN KEY (`return_stage_id`) REFERENCES `production_stage` (`id`);
ALTER TABLE `lab_disposition` ADD CONSTRAINT `fk_lab_disposition_remake_job` FOREIGN KEY (`remake_job_id`) REFERENCES `production_job` (`id`);
ALTER TABLE `lab_disposition` ADD CONSTRAINT `fk_lab_disposition_decided_by` FOREIGN KEY (`decided_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `warranty_ticket` ADD CONSTRAINT `fk_warranty_ticket_rx_order` FOREIGN KEY (`rx_order_id`) REFERENCES `rx_order` (`id`);
ALTER TABLE `warranty_ticket` ADD CONSTRAINT `fk_warranty_ticket_created_by` FOREIGN KEY (`created_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_defect_group` FOREIGN KEY (`defect_group_id`) REFERENCES `defect_group` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_qc_by` FOREIGN KEY (`qc_by`) REFERENCES `employee` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_requested_by` FOREIGN KEY (`requested_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_received_by` FOREIGN KEY (`received_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `warranty_request` ADD CONSTRAINT `fk_warranty_request_released_by` FOREIGN KEY (`released_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `attachment` ADD CONSTRAINT `fk_attachment_delivery` FOREIGN KEY (`delivery_id`) REFERENCES `delivery` (`id`);
ALTER TABLE `attachment` ADD CONSTRAINT `fk_attachment_defect_report` FOREIGN KEY (`defect_report_id`) REFERENCES `defect_report` (`id`);
ALTER TABLE `attachment` ADD CONSTRAINT `fk_attachment_warranty_request` FOREIGN KEY (`warranty_request_id`) REFERENCES `warranty_request` (`id`);
ALTER TABLE `attachment` ADD CONSTRAINT `fk_attachment_payment_request` FOREIGN KEY (`payment_request_id`) REFERENCES `payment_request` (`id`);
ALTER TABLE `attachment` ADD CONSTRAINT `fk_attachment_uploaded_by` FOREIGN KEY (`uploaded_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `system_parameter` ADD CONSTRAINT `fk_system_parameter_updated_by` FOREIGN KEY (`updated_by`) REFERENCES `user_account` (`id`);
ALTER TABLE `refresh_token` ADD CONSTRAINT `fk_refresh_token_user` FOREIGN KEY (`user_id`) REFERENCES `user_account` (`id`);
ALTER TABLE `audit_revision_entity` ADD CONSTRAINT `fk_audit_revision_entity_rev` FOREIGN KEY (`rev`) REFERENCES `audit_revision` (`id`);

-- ---------------------------------------------------------------- SEED / REFERENCE DATA
START TRANSACTION;
-- Roles of section 4.1
INSERT INTO `role` (`id`, `code`, `name`, `description`) VALUES
  (1, 'DEALER', 'Dealer – Head Office', 'Dealer head-office account'),
  (2, 'BRANCH', 'Dealer – Branch', 'Dealer branch account'),
  (3, 'SALES', 'Sales', 'Sales staff'),
  (4, 'CS', 'CS/Lab', 'Customer service / lab office'),
  (5, 'LAB_LEADER', 'Lab Leader', 'Head of the production lab'),
  (6, 'QC', 'QC', 'Quality control'),
  (7, 'WORKER', 'Production Worker', 'Shop-floor worker (station PIN)'),
  (8, 'ACCOUNTANT', 'Accountant', 'Accounting'),
  (9, 'DIRECTOR', 'Director', 'Board of Directors'),
  (10, 'ADMIN', 'System Admin', 'System administration and catalog');
-- Order statuses of Table 2.7
INSERT INTO `order_status` (`id`, `code`, `name`) VALUES
  (1, 'DRAFT', 'Draft'),
  (2, 'PENDING', 'Pending'),
  (3, 'RETURNED', 'Returned for clarification'),
  (4, 'RECEIVED', 'Received'),
  (5, 'WAITING_BLANK', 'Waiting Blank'),
  (6, 'REJECTED', 'Rejected'),
  (7, 'READY_FOR_PRODUCTION', 'Ready for production'),
  (8, 'IN_PROCESS', 'In Process'),
  (9, 'READY_TO_DELIVERY', 'Ready to Delivery'),
  (10, 'ON_DELIVERING', 'On Delivering'),
  (11, 'SUCCESS_DELIVERY', 'Success Delivery'),
  (12, 'FAIL_DELIVERY', 'Fail Delivery'),
  (13, 'WARRANTY_IN_PROGRESS', 'Warranty In Progress'),
  (14, 'CANCELLED', 'Cancelled');
-- Reasons for cannot-produce reports (UC-LL-03)
INSERT INTO `reason_category` (`id`, `name`) VALUES
  (1, 'Exceeds CNC generator capacity'),
  (2, 'Base curve incompatible with diopter'),
  (3, 'Center puncture risk'),
  (4, 'No compatible blank available'),
  (5, 'Other reason');
-- Lens attribute lookups (the full lists come from the catalog import, FILE-01)
INSERT INTO `lens_type` (`id`, `code`, `name`) VALUES
  (1, 'SV', 'Single vision'),
  (2, 'BF', 'Bifocal'),
  (3, 'PAL', 'Progressive');
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES
  (1, '1.50', 1.5),
  (2, '1.53 Trivex', 1.53),
  (3, '1.56', 1.56),
  (4, '1.60 MR-8', 1.6),
  (5, '1.60 PMX', 1.6),
  (6, '1.67 MR-7', 1.67),
  (7, '1.70', 1.7),
  (8, '1.74 MR-10', 1.74);
INSERT INTO `lens_design` (`id`, `name`) VALUES
  (1, 'Standard'),
  (2, 'Smart Thin');
-- Production configuration (V.3.3, GBR-SA-07; maintained in UC-SA-15)
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES
  (1, 'Coat One', 0),
  (2, 'HYD Crystal', 1),
  (3, 'HYD Diamond', 1),
  (4, 'Blue Relax', 1),
  (5, 'DriveXPRO', 1);
INSERT INTO `production_stage` (`id`, `stage_no`, `name`, `is_batch`, `is_active`) VALUES
  (1, 1, 'Preparation', 0, 1),
  (2, 2, 'Surface', 0, 1),
  (3, 3, 'QC1', 0, 1),
  (4, 4, 'Hard Coat', 1, 1),
  (5, 5, 'AR Coat', 1, 1),
  (6, 6, 'Printing', 0, 1),
  (7, 7, 'QC2', 0, 1),
  (8, 8, 'Packing', 0, 1);
INSERT INTO `production_step` (`id`, `stage_id`, `seq`, `name`, `std_minutes`, `is_qc_step`, `is_active`) VALUES
  (1, 1, 1, 'Prepare blank', NULL, 0, 1),
  (2, 1, 2, 'Apply tapping', NULL, 0, 1),
  (3, 1, 3, 'Blocking', NULL, 0, 1),
  (4, 1, 4, 'Wait after blocking', 60, 0, 1),
  (5, 2, 1, 'Generating', NULL, 0, 1),
  (6, 2, 2, 'Polishing', NULL, 0, 1),
  (7, 2, 3, 'Laser engraving', NULL, 0, 1),
  (8, 2, 4, 'Deblocking', NULL, 0, 1),
  (9, 2, 5, 'Cleaning', NULL, 0, 1),
  (10, 2, 6, 'Tinting (optional)', NULL, 0, 1),
  (11, 3, 1, 'QC1', NULL, 1, 1),
  (12, 4, 1, 'Hard coating', NULL, 0, 1),
  (13, 4, 2, 'Curing', 210, 0, 1),
  (14, 5, 1, 'AR coating (HMC)', NULL, 0, 1),
  (15, 6, 1, 'Stamping', 2, 0, 1),
  (16, 7, 1, 'QC2', NULL, 1, 1),
  (17, 8, 1, 'Packing', NULL, 0, 1);
-- Defect groups (GBR-QC-11) and one default code per group (UC-SA-16 adds the rest)
INSERT INTO `defect_group` (`id`, `code`, `name`) VALUES
  (1, 'G1', 'Design'),
  (2, 'G2', 'Wrong design'),
  (3, 'G3', 'Wrong order entry'),
  (4, 'G4', 'Wrong blank'),
  (5, 'G5', 'Surface'),
  (6, 'G6', 'Hard coat'),
  (7, 'G7', 'AR coat'),
  (8, 'G8', 'Other');
INSERT INTO `defect_code` (`id`, `code`, `defect_group_id`, `name`) VALUES
  (1, 'DC01', 1, 'Design defect'),
  (2, 'DC02', 2, 'Wrong design'),
  (3, 'DC03', 3, 'Wrong order entry'),
  (4, 'DC04', 4, 'Wrong blank'),
  (5, 'DC05', 5, 'Surface defect'),
  (6, 'DC06', 6, 'Hard coat defect'),
  (7, 'DC07', 7, 'AR coat defect'),
  (8, 'OTHER', 8, 'Other reason');
-- Default technical limits (V.3.1); lens_design_id = 2 rows are the Smart Thin limits (V5)
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`) VALUES
  (1, 1, 1, NULL, -10, 6, -6, 0, 10),
  (2, 1, 2, NULL, -10, 6, -6, 0, 10),
  (3, 1, 3, NULL, -12, 6, -6, 0, 12),
  (4, 1, 4, NULL, -13, 10, -6, 0, 13),
  (5, 1, 6, NULL, -16, 8, -6, 0, 16),
  (6, 1, 7, NULL, -18, 12, -6, 0, 18),
  (7, 1, 8, NULL, -20, 16, -6, 0, 20),
  (8, 2, 1, NULL, -6, 4, -4, 0, 6),
  (9, 2, 2, NULL, -8, 6, -4, 0, 8),
  (10, 2, 3, NULL, -8, 6, -4, 0, 8),
  (11, 2, 4, NULL, -8, 6, -4, 0, 8),
  (12, 3, 1, NULL, -10, 6, -6, 0, 10),
  (13, 3, 2, NULL, -10, 6, -6, 0, 10),
  (14, 3, 3, NULL, -10, 6, -6, 0, 10),
  (15, 3, 4, NULL, -12, 8, -6, 0, 12),
  (16, 3, 6, NULL, -14, 9, -6, 0, 14),
  (17, 3, 7, NULL, -16, 10, -6, 0, 16),
  (18, 3, 8, NULL, -20, 13, -6, 0, 20),
  (19, 1, 4, 2, -20, 16, -6, 0, 20),
  (20, 1, 5, 2, -20, 16, -6, 0, 20),
  (21, 1, 6, 2, -22, 16, -6, 0, 22),
  (22, 1, 8, 2, -24, 16, -6, 0, 24);
-- System parameters (UC-SA-13, GBR-SA-06). MAX_CREDIT_LIMIT and the bank account must be set by the System Admin.
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`) VALUES
  (1, 'MIN_CREDIT_LIMIT', '5000000', 'INT', '0', '999999999999', 'VND', 'Minimum credit limit; a new dealer starts here (GBR-AC-04)'),
  (2, 'MAX_CREDIT_LIMIT', '500000000', 'INT', '0', '999999999999', 'VND', 'Maximum credit limit (GBR-AC-04) - set by the System Admin'),
  (3, 'DEFAULT_PAYMENT_TERM_DAYS', '30', 'INT', '1', '365', 'day', 'Default RX payment term (GBR-AC-06)'),
  (4, 'CREDIT_WARNING_PERCENT', '80', 'INT', '1', '100', '%', 'Credit status Near limit from this % of the limit (GBR-AC-07, GBR-CM-17)'),
  (5, 'MAX_DISCOUNT_PERCENT', '65', 'DECIMAL', '0', '100', '%', 'Discount above this needs Director approval (GBR-CM-19)'),
  (6, 'DUE_SOON_DAYS', '1', 'INT', '0', '30', 'day', 'Due-soon highlight of orders (GBR-CM-27)'),
  (7, 'LOGIN_LOCK_THRESHOLD', '5', 'INT', '3', '10', 'time', 'Failed sign-ins before the account is locked'),
  (8, 'LOGIN_LOCK_MINUTES', '15', 'INT', '1', '1440', 'minute', 'Lock period'),
  (9, 'STATION_IDLE_MINUTES', '5', 'INT', '1', '60', 'minute', 'Automatic sign-out of a shared station (GBR-WK-02)'),
  (10, 'DEFECT_RATE_TARGET_PERCENT', '5', 'DECIMAL', '0', '100', '%', 'Target defect rate (GBR-DR-04)'),
  (11, 'DASHBOARD_ALERT_PERCENT', '10', 'DECIMAL', '0', '100', '%', 'Dashboard alert threshold (GBR-DR-04)'),
  (12, 'DASHBOARD_ALERT_MIN_LENSES', '15', 'INT', '1', '10000', 'lens', 'Minimum lenses per quarter for an alert (GBR-DR-04)'),
  (13, 'DASHBOARD_MIN_SAMPLE', '10', 'INT', '1', '10000', 'lens', 'Minimum sample size (GBR-DR-04)'),
  (14, 'FACTORY_BANK_NAME', '', 'STRING', NULL, NULL, NULL, 'Factory bank (GBR-SL-14) - set by the System Admin'),
  (15, 'FACTORY_BANK_ACCOUNT_NO', '', 'STRING', NULL, NULL, NULL, 'Factory bank account number (GBR-SL-14)'),
  (16, 'FACTORY_BANK_ACCOUNT_NAME', '', 'STRING', NULL, NULL, NULL, 'Factory bank account name (GBR-SL-14)');
-- ---------------------------------------------------------------- INITIAL SEED DATA (ACCOUNTS, ROLES, CATALOG, SAMPLES)

-- 1. User Accounts for all 10 roles (password for all: password123)
-- bcrypt hash: $2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`) VALUES
  (1, 'admin', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'admin@ipoms.local', '0900000001', 'ACTIVE', 0),
  (2, 'director', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'director@ipoms.test', '0900000002', 'ACTIVE', 0),
  (3, 'accountant', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'accountant@ipoms.test', '0900000003', 'ACTIVE', 0),
  (4, 'sales', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'sales@ipoms.test', '0900000004', 'ACTIVE', 0),
  (5, 'cs', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'cs@ipoms.test', '0900000005', 'ACTIVE', 0),
  (6, 'lablead', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'lablead@ipoms.test', '0900000006', 'ACTIVE', 0),
  (7, 'qc', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'qc@ipoms.test', '0900000007', 'ACTIVE', 0),
  (8, 'worker', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'worker@ipoms.test', '0900000008', 'ACTIVE', 0),
  (9, 'dealer', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'dealer@ipoms.test', '0900000009', 'ACTIVE', 0),
  (10, 'branch', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'branch@ipoms.test', '0900000010', 'ACTIVE', 0);

-- 2. Link Roles in user_role
-- 1: DEALER, 2: BRANCH, 3: SALES, 4: CS, 5: LAB_LEADER, 6: QC, 7: WORKER, 8: ACCOUNTANT, 9: DIRECTOR, 10: ADMIN
INSERT INTO `user_role` (`user_id`, `role_id`) VALUES
  (1, 10),
  (2, 9),
  (3, 8),
  (4, 3),
  (5, 4),
  (6, 5),
  (7, 6),
  (8, 7),
  (9, 1),
  (10, 2);

-- 3. Employees for internal staff (Station PIN: 123456 -> $2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2)
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`) VALUES
  (1, 1, 'admin', NULL, 'System Administrator', '0900000001', 'IT', 'Administrator', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (2, 2, 'director', NULL, 'Lâm Quốc Việt', '0900000002', 'BOARD', 'Director', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (3, 3, 'accountant', NULL, 'Vũ Minh Châu', '0900000003', 'FINANCE', 'Chief Accountant', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (4, 4, 'sales', 'SL-01', 'Nguyễn Thanh Hà', '0900000004', 'SALES', 'Sales Executive', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (5, 5, 'cs', NULL, 'CS / Lab Office', '0900000005', 'CUSTOMER_SERVICE', 'CS Staff', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (6, 6, 'lablead', NULL, 'Trần Văn Trưởng', '0900000006', 'PRODUCTION', 'Lab Leader', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (7, 7, 'qc', NULL, 'Lê Thị Kiểm Định', '0900000007', 'QUALITY', 'QC Inspector', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (8, 8, 'worker', NULL, 'Phạm Văn Thợ', '0900000008', 'PRODUCTION', 'Technician', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE');

-- 4. Sample Dealer, Branch and Sales Assignment
INSERT INTO `dealer` (`id`, `dealer_code`, `code_status`, `name`, `tax_code`, `address`, `phone`, `email`, `contact_person`, `default_discount_pct`, `credit_limit`, `payment_term_days`, `status`, `head_office_user_id`, `created_by`) VALUES
  (1, 'DLR-HN-001', 'VERIFIED', 'Công ty Kính Mắt Việt Tiệp', '0101234567', '123 Cầu Giấy, Hà Nội', '0987654321', 'contact@viettiepoptics.vn', 'Nguyễn Văn Đại Lý', 0.00, 50000000, 30, 'ACTIVE', 9, 1);

INSERT INTO `branch` (`id`, `dealer_id`, `branch_code`, `name`, `address`, `receiver_name`, `phone`, `email`, `user_id`, `status`, `created_by`) VALUES
  (1, 1, 'CN-01', 'Chi nhánh Cầu Giấy', '123 Cầu Giấy, Hà Nội', 'Nguyễn Văn Chi Nhánh', '0987654321', 'branch01@viettiepoptics.vn', 10, 'ACTIVE', 1);

INSERT INTO `sales_assignment` (`id`, `dealer_id`, `sales_employee_id`, `start_at`, `assigned_by`) VALUES
  (1, 1, 4, NOW(), 1);

-- 5. Standard Catalog Import, Brand, Vision Zone, Materials
INSERT INTO `catalog_import` (`id`, `import_type`, `version_no`, `file_name`, `is_current`, `imported_by`) VALUES
  (1, 'LENS', 1, 'catalog_lens.xlsx', 1, 1),
  (2, 'BLANK', 1, 'catalog_blank.xlsx', 1, 1);

INSERT INTO `brand` (`id`, `name`) VALUES
  (1, 'ZENOPTIC');

INSERT INTO `vision_zone` (`id`, `name`) VALUES
  (1, 'Standard');

INSERT INTO `lens_material` (`id`, `name`) VALUES
  (1, 'CR-39'),
  (2, 'MR-8');

-- 6. Standard Lens Products
INSERT INTO `lens_product` (`id`, `daisy_code`, `name_daisy`, `name_full`, `lw_code`, `brand_id`, `lens_type_id`, `lens_design_id`, `vision_zone_id`, `refractive_index_id`, `lens_material_id`, `coating_id`, `retail_price_pair`, `retail_price_piece`, `status`, `catalog_import_id`, `created_by`) VALUES
  (1, 'D-SV156HC', 'Single Vision 1.56 Coat One', 'ZENOPTIC Single Vision 1.56 Coat One Hard Coating', 'SV156HC', 1, 1, 1, 1, 3, 1, 1, 900000, 450000, 'ACTIVE', 1, 1),
  (2, 'D-SV160AR', 'Single Vision 1.60 Nano Crystal AR', 'ZENOPTIC Single Vision 1.60 Nano Crystal AR Coating', 'SV160AR', 1, 1, 1, 1, 4, 2, 2, 1200000, 600000, 'ACTIVE', 1, 1);

-- 7. Standard Blanks & Conversions
INSERT INTO `blank` (`id`, `catalog_import_id`, `blank_code`, `brand_id`, `refractive_index_id`, `lens_material_id`, `base`, `dia`, `blank_type`) VALUES
  (1, 2, 'BLK-CR39-156-BASE4', 1, 3, 1, 4.00, 65, 'SV'),
  (2, 2, 'BLK-MR8-160-BASE4', 1, 4, 2, 4.00, 70, 'SV'),
  (3, 2, 'BLK-MR8-160-BASE6', 1, 4, 2, 6.00, 70, 'SV');

INSERT INTO `lens_blank_conversion` (`id`, `catalog_import_id`, `lens_product_id`, `blank_id`) VALUES
  (1, 2, 1, 1),
  (2, 2, 2, 2),
  (3, 2, 2, 3);

-- 8. Code Sequence initialization
INSERT INTO `code_sequence` (`code_type`, `period`, `last_seq`) VALUES
  ('ORDER', DATE_FORMAT(NOW(), '%y%m'), 2);

-- 9. Sample RX Orders in RECEIVED status (Ready for Lab Leader flow)
INSERT INTO `rx_order` (
  `id`, `order_code`, `dealer_id`, `branch_id`, `created_by`, `order_source`,
  `sales_employee_id`, `store_staff_name`, `customer_name`, `customer_phone`,
  `order_status_id`, `hold_credit`, `hold_discount`, `is_urgent`, `expected_date`,
  `discount_input`, `discount_pct`, `retail_total`, `discount_amount`, `total_amount`,
  `payment_term_days`, `note`, `submitted_at`, `is_deleted`, `created_at`, `updated_at`, `version`
) VALUES (
  101, 'DLR-HN-001_CN-01-2611-001', 1, 1, 9, 'DEALER',
  4, 'KTV Hoàng Văn Nam', 'Trần Văn An', '0987654321',
  4, 0, 0, 0, DATE_ADD(CURDATE(), INTERVAL 3 DAY),
  'PERCENT', 0.00, 1200000, 0, 1200000,
  30, 'Đơn kính cận loạn 1.60 AR Nano Crystal - Chờ Lab Leader thiết lập sản xuất', NOW(), 0, NOW(), NOW(), 0
), (
  102, 'DLR-HN-001_CN-01-2611-002', 1, 1, 9, 'DEALER',
  4, 'KTV Lê Thu Trang', 'Nguyễn Thị Bình', '0912345678',
  4, 0, 0, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY),
  'PERCENT', 5.00, 900000, 45000, 855000,
  30, 'Đơn kính cận 1.56 Coat One (đơn gấp) - Chờ Lab Leader thiết lập sản xuất', NOW(), 0, NOW(), NOW(), 0
);

INSERT INTO `order_item` (
  `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
  `unit_price`, `line_total`, `frame_type`, `frame_shape`,
  `frame_a`, `frame_b`, `frame_c`, `frame_d`, `bvd`, `pantoscopic_tilt`, `note`
) VALUES (
  101, 101, 1, 2, 'PAIR', 1,
  1200000, 1200000, 'FULL_RIM', 'RECTANGLE',
  54.0, 38.0, 18.0, 140.0, 12.0, 8.0, 'Cặp kính cận loạn học sinh'
), (
  102, 102, 1, 1, 'PAIR', 1,
  900000, 900000, 'NYLON', 'OVAL',
  52.0, 36.0, 17.0, 138.0, 12.0, 7.0, 'Kính cận độ nhẹ'
);

INSERT INTO `order_eye` (
  `id`, `order_item_id`, `side`, `sph`, `cyl`, `axis`, `pd_far`, `pd_near`, `fitting_height`, `base`, `dia`, `over_limit`
) VALUES 
  (101, 101, 'R', -3.00, -0.75, 90, 31.0, 29.0, 19.0, 4.00, 70, 0),
  (102, 101, 'L', -2.50, -0.50, 85, 31.5, 29.5, 19.0, 4.00, 70, 0),
  (103, 102, 'R', -1.50, 0.00, NULL, 30.5, 28.5, 18.5, 4.00, 65, 0),
  (104, 102, 'L', -1.75, -0.25, 180, 31.0, 29.0, 18.5, 4.00, 65, 0);

INSERT INTO `order_status_history` (`rx_order_id`, `from_status_id`, `to_status_id`, `changed_by`, `changed_at`, `reason`) VALUES 
  (101, 1, 2, 9, DATE_SUB(NOW(), INTERVAL 15 MINUTE), 'Đại lý gửi đơn lên hệ thống'),
  (101, 2, 4, 5, NOW(), 'CS đã tiếp nhận và chuyển giao cho Lab Leader'),
  (102, 1, 2, 9, DATE_SUB(NOW(), INTERVAL 10 MINUTE), 'Đại lý gửi đơn lên hệ thống'),
  (102, 2, 4, 5, NOW(), 'CS đã tiếp nhận và chuyển giao cho Lab Leader');

-- 10. Sample Delivered Order 103 with Warranty Ticket & Awaiting QC Claim
INSERT INTO `rx_order` (
  `id`, `order_code`, `dealer_id`, `branch_id`, `created_by`, `order_source`,
  `sales_employee_id`, `store_staff_name`, `customer_name`, `customer_phone`,
  `order_status_id`, `hold_credit`, `hold_discount`, `is_urgent`, `requested_date`, `expected_date`,
  `discount_input`, `discount_pct`, `retail_total`, `discount_amount`, `total_amount`,
  `note`, `submitted_at`, `delivered_date`, `is_deleted`, `created_at`, `updated_at`, `version`
) VALUES (
  103, 'DLR-HN-001_CN-01-2611-003', 1, 1, 10, 'BRANCH',
  4, 'Chi nhánh Cầu Giấy', 'Lê Hoàng Long', '0988776655',
  11, 0, 0, 0, '2026-11-05', '2026-11-07',
  'PERCENT', 0.00, 1500000, 0, 1500000,
  'Đơn hàng gốc đã giao thành công', '2026-11-01 08:30:00', '2026-11-08', 0, '2026-11-01 08:00:00', '2026-11-08 14:00:00', 0
);

INSERT INTO `order_item` (
  `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
  `unit_price`, `line_total`
) VALUES (
  103, 103, 1, 1, 'PAIR', 1, 1500000, 1500000
);

INSERT INTO `order_eye` (`id`, `order_item_id`, `side`, `sph`, `cyl`, `axis`, `pd_far`) VALUES
  (105, 103, 'R', -2.50, -0.50, 90, 31.0),
  (106, 103, 'L', -2.75, -0.75, 85, 31.5);

INSERT INTO `production_job` (
  `id`, `order_item_id`, `job_no`, `attempt_no`, `attempt_type`,
  `job_active`, `status`, `approved_by`, `approved_at`
) VALUES (
  103, 103, '140203', 1, 'ORIGINAL', 0, 'COMPLETED', 6, '2026-11-02 09:00:00'
);

INSERT INTO `warranty_ticket` (
  `id`, `ticket_code`, `rx_order_id`, `source`, `created_by`, `created_at`
) VALUES (
  1, 'WT-2611-001', 103, 'AUTO', NULL, '2026-11-08 15:00:00'
);

INSERT INTO `warranty_request` (
  `id`, `request_code`, `order_item_id`, `eye`, `defect_group_id`, `description`,
  `old_lens_status`, `request_status`, `processing_status`,
  `requested_by`, `requested_at`, `received_by`, `received_at`
) VALUES (
  1, 'WR-2611-001', 103, 'BOTH', 5,
  'Khách hàng phản ánh tròng kính bị bong tróc váng sau 1 tuần sử dụng',
  'NOT_SENT', 'ACCEPTED', 'AWAITING_QC',
  10, '2026-11-15 10:00:00', 5, '2026-11-15 14:00:00'
);

INSERT INTO `code_sequence` (`code_type`, `period`, `last_seq`) VALUES
  ('WT', DATE_FORMAT(NOW(), '%y%m'), 1),
  ('WR', DATE_FORMAT(NOW(), '%y%m'), 1);

COMMIT;
