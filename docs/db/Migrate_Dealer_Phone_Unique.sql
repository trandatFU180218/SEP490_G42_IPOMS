-- UC-SL-03 / GBR-SL-06: dealer phone numbers must be unique.
USE `ipoms`;

ALTER TABLE dealer
    ADD CONSTRAINT uq_dealer_phone UNIQUE (phone);
