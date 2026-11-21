USE `ipoms`;

-- V13 - Section C finance schema completion.
--
-- WHY: develop V15 changed the order's first-delivery value from DATE to DATETIME so the exact
-- first ON_DELIVERING transition is preserved while accounting DTOs continue to expose a VN date.
-- WHAT: align existing V11 databases with RxOrder.deliveredDate; fresh databases already use DATETIME.
ALTER TABLE `rx_order`
  MODIFY COLUMN `delivered_date` DATETIME NULL
  COMMENT 'first On Delivering datetime: debt starts here; settlement FIFO orders delivered earliest first';

-- WHY: UC-AC-07 permits Accountant/Director to approve a RAISE_LIMIT request with a value
-- different from the value proposed by Sales. V11 stores proposed_limit but has no durable field
-- for the reviewer's final value, so the audit trail and request detail cannot show what was
-- actually approved after the dealer limit changes again.
--
-- WHAT: store the final reviewed limit on credit_request. It remains NULL for rejected requests
-- and for RELEASE_HELD_ORDER requests. decision_note already stores the optional approval note or
-- mandatory rejection reason, therefore no second free-text column is introduced.
ALTER TABLE `credit_request`
  ADD COLUMN `approved_limit` DECIMAL(15,0) NULL AFTER `proposed_limit`;

ALTER TABLE `credit_request`
  ADD CONSTRAINT `chk_credit_request_approved_limit`
  CHECK (`approved_limit` IS NULL OR (`request_type` = 'RAISE_LIMIT' AND `approved_limit` >= 0));

-- WHY: GBR-CM-17 requires a credit decision to preserve the figures visible at submission.
-- Recalculating open orders or overdue debt later would rewrite history after deliveries/payments.
-- WHAT: persist the missing open-order and overdue portions of the immutable request snapshot.
ALTER TABLE `credit_request`
  ADD COLUMN `snap_open_orders` DECIMAL(15,0) NOT NULL DEFAULT 0 AFTER `snap_current_debt`,
  ADD COLUMN `snap_overdue_count` BIGINT NOT NULL DEFAULT 0 AFTER `snap_credit_used`,
  ADD COLUMN `snap_overdue_amount` DECIMAL(15,0) NOT NULL DEFAULT 0 AFTER `snap_overdue_count`;

-- WHY: UC-AC-06 requires proposal attachments on a credit request and UC-DR-07 requires the
-- dealer business-license file, but V11 attachment ownership has neither target.
-- WHAT: add both owners and extend the exactly-one-owner constraint without changing existing files.
ALTER TABLE `attachment`
  DROP CHECK `chk_attachment_owner`,
  ADD COLUMN `credit_request_id` BIGINT NULL AFTER `payment_request_id`,
  ADD COLUMN `dealer_id` BIGINT NULL AFTER `credit_request_id`,
  ADD KEY `idx_attachment_credit_request` (`credit_request_id`),
  ADD KEY `idx_attachment_dealer` (`dealer_id`),
  ADD CONSTRAINT `fk_attachment_credit_request`
    FOREIGN KEY (`credit_request_id`) REFERENCES `credit_request` (`id`),
  ADD CONSTRAINT `fk_attachment_dealer`
    FOREIGN KEY (`dealer_id`) REFERENCES `dealer` (`id`),
  ADD CONSTRAINT `chk_attachment_owner`
    CHECK (((`delivery_id` IS NOT NULL) + (`defect_report_id` IS NOT NULL)
      + (`warranty_request_id` IS NOT NULL) + (`payment_request_id` IS NOT NULL)
      + (`credit_request_id` IS NOT NULL) + (`dealer_id` IS NOT NULL)
      + (`rx_order_id` IS NOT NULL)) = 1);

-- WHY: UC-SA-15 and UC-SA-16 expose concurrent Admin/Lab Leader edit screens. Their API contract
-- requires optimistic locking, but V11 has no version columns for steps or defect master data.
-- WHAT: add JPA @Version counters; existing rows start at version 0 and no business value changes.
ALTER TABLE `production_step`
  ADD COLUMN `version` INT NOT NULL DEFAULT 0 COMMENT 'Optimistic lock for UC-SA-15';
ALTER TABLE `defect_group`
  ADD COLUMN `version` INT NOT NULL DEFAULT 0 COMMENT 'Optimistic lock for UC-SA-16';
ALTER TABLE `defect_code`
  ADD COLUMN `version` INT NOT NULL DEFAULT 0 COMMENT 'Optimistic lock for UC-SA-16';

-- WHY: the SRS requires actor, time, reason and old/new values for Accountant decisions,
-- Director approvals, price-list publication and Admin production configuration changes.
-- Merely annotating service methods keeps the reason in memory but does not persist entity history.
-- WHAT: Envers audit snapshots for every new Section C aggregate. REV points to audit_revision,
-- where AuditRevisionListener stores the actor, IP address and mandatory business reason.
CREATE TABLE `credit_request_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `request_code` VARCHAR(20) NULL, `dealer_id` BIGINT NULL, `rx_order_id` BIGINT NULL,
  `request_type` VARCHAR(20) NULL, `proposed_limit` DECIMAL(15,0) NULL,
  `approved_limit` DECIMAL(15,0) NULL, `snap_credit_limit` DECIMAL(15,0) NULL,
  `snap_current_debt` DECIMAL(15,0) NULL, `snap_open_orders` DECIMAL(15,0) NULL,
  `snap_credit_used` DECIMAL(15,0) NULL, `snap_overdue_count` BIGINT NULL,
  `snap_overdue_amount` DECIMAL(15,0) NULL,
  `reason` VARCHAR(500) NULL, `status` VARCHAR(20) NULL, `requested_by` BIGINT NULL,
  `requested_at` DATETIME NULL, `decided_by` BIGINT NULL, `decided_at` DATETIME NULL,
  `decision_note` VARCHAR(500) NULL, `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_credit_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: old/new credit-request decisions; WHY: GBR-AC-13 auditability.';

CREATE TABLE `payment_request_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `request_code` VARCHAR(20) NULL, `dealer_id` BIGINT NULL,
  `request_amount` DECIMAL(15,0) NULL, `transfer_content` VARCHAR(50) NULL,
  `note` VARCHAR(255) NULL, `status` VARCHAR(20) NULL, `debt_at_creation` DECIMAL(15,0) NULL,
  `evidence_submitted_at` DATETIME NULL, `evidence_submitted_by` BIGINT NULL,
  `actual_amount` DECIMAL(15,0) NULL, `received_date` DATE NULL, `bank_ref` VARCHAR(50) NULL,
  `created_by` BIGINT NULL, `created_at` DATETIME NULL, `decided_by` BIGINT NULL,
  `decided_at` DATETIME NULL, `reject_reason` VARCHAR(255) NULL, `cancelled_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_payment_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: payment reconciliation history; WHY: four-eyes decisions must be traceable.';

CREATE TABLE `approval_request_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `request_code` VARCHAR(20) NULL, `request_type` VARCHAR(20) NULL,
  `dealer_id` BIGINT NULL, `rx_order_id` BIGINT NULL, `warranty_request_id` BIGINT NULL,
  `requested_value` DECIMAL(15,2) NULL, `permitted_value` DECIMAL(15,2) NULL,
  `reason` VARCHAR(500) NULL, `status` VARCHAR(20) NULL, `requested_by` BIGINT NULL,
  `requested_at` DATETIME NULL, `decided_by` BIGINT NULL, `decided_at` DATETIME NULL,
  `decision_note` VARCHAR(500) NULL, `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_approval_request_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: Director approval snapshots; WHY: first decision is final and auditable.';

CREATE TABLE `sales_assignment_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `dealer_id` BIGINT NULL, `sales_employee_id` BIGINT NULL,
  `start_at` DATETIME NULL, `end_at` DATETIME NULL, `reason` VARCHAR(255) NULL,
  `assigned_by` BIGINT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_sales_assignment_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: Sales ownership history; WHY: reassignment needs user, time, values and reason.';

CREATE TABLE `price_list_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `version_code` VARCHAR(20) NULL, `effective_from` DATE NULL, `status` VARCHAR(20) NULL,
  `published_by` BIGINT NULL, `published_at` DATETIME NULL, `created_by` BIGINT NULL,
  `created_at` DATETIME NULL, `updated_at` DATETIME NULL, `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_price_list_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: price-list lifecycle history; WHY: publication changes commercial prices.';

CREATE TABLE `price_list_item_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `price_list_id` BIGINT NULL, `lens_product_id` BIGINT NULL,
  `additional_service_id` BIGINT NULL, `retail_price_pair` DECIMAL(15,0) NULL,
  `retail_price_piece` DECIMAL(15,0) NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_price_list_item_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: price values per version; WHY: old/new published prices must remain reconstructable.';

CREATE TABLE `production_step_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `stage_id` BIGINT NULL, `seq` INT NULL, `name` VARCHAR(60) NULL,
  `std_minutes` INT NULL, `is_qc_step` TINYINT(1) NULL, `is_active` TINYINT(1) NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_production_step_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: production-step changes; WHY: timing/routing edits affect KPI and execution.';

CREATE TABLE `defect_group_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `code` VARCHAR(10) NULL, `name` VARCHAR(100) NULL, `is_active` TINYINT(1) NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_defect_group_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: defect-group rename history; WHY: reports must retain an attributable master-data change.';

CREATE TABLE `defect_code_AUD` (
  `id` BIGINT NOT NULL, `REV` INT NOT NULL, `REVTYPE` TINYINT NULL,
  `code` VARCHAR(10) NULL, `defect_group_id` BIGINT NULL, `name` VARCHAR(150) NULL,
  `is_active` TINYINT(1) NULL, `updated_by` BIGINT NULL, `updated_at` DATETIME NULL,
  `version` INT NULL,
  PRIMARY KEY (`id`,`REV`),
  CONSTRAINT `fk_defect_code_aud_rev` FOREIGN KEY (`REV`) REFERENCES `audit_revision` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='WHAT: defect-code old/new values; WHY: used codes cannot be silently repurposed.';
