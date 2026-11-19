USE ipoms;

ALTER TABLE code_sequence
    DROP CHECK chk_code_sequence_type,
    ADD CONSTRAINT chk_code_sequence_type
        CHECK (code_type IN (
            'ORDER', 'CR', 'AP', 'PR', 'WT', 'WR', 'SH', 'HC', 'AR', 'DEALER_TMP'
        ));

-- Đặt 0 nếu DB chưa từng cấp mã tạm.
-- Nếu đã cấp, thay 0 bằng số lớn nhất từng cấp, kể cả mã đã đổi.
SET @last_dealer_tmp = 0;

INSERT INTO code_sequence (code_type, period, last_seq)
VALUES ('DEALER_TMP', '0000', @last_dealer_tmp);
