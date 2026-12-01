ALTER TABLE additional_service
    ADD COLUMN tint_type VARCHAR(20) NULL,
    ADD CONSTRAINT chk_additional_service_tint_type
        CHECK (tint_type IN ('SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'));
