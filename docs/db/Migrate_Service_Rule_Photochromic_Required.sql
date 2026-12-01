ALTER TABLE service_rule
    ADD COLUMN photochromic_required TINYINT(1) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_service_rule_photochromic
        CHECK (photochromic_required = 0 OR photochromic_allowed = 1);
