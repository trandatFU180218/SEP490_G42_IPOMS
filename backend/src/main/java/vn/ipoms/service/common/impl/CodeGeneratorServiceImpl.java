package vn.ipoms.service.common.impl;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.common.CodeSequence;
import vn.ipoms.entity.common.CodeSequenceId;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.common.CodeSequenceRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
public class CodeGeneratorServiceImpl implements CodeGeneratorService {

    private final CodeSequenceRepository codeSequenceRepository;
    private final EntityManager entityManager;

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String nextPeriodSeq(CodeType type) {
        String period = DateTimeUtils.now().format(DateTimeFormatter.ofPattern(type.getPeriodPattern()));
        CodeSequenceId id = new CodeSequenceId(type, period);

        // First code of a new period: the row is created here. The primary key still guards
        // against two transactions creating it at the same moment.
        CodeSequence sequence = codeSequenceRepository.findForUpdate(id)
                .orElseGet(() -> codeSequenceRepository.saveAndFlush(
                        CodeSequence.builder().id(id).build()));

        int seq = sequence.getLastSeq() + 1;
        sequence.setLastSeq(seq);

        String paddedSeq = String.format("%0" + type.getMinSeqDigits() + "d", seq);
        return period + "-" + paddedSeq;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String nextCode(CodeType type) {
        return type.getPrefix() + "-" + nextPeriodSeq(type);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateShipmentNo() {
        return nextCode(CodeType.SH);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateCoatingBatchCode(String stageCode) {
        CodeType type = "AR".equalsIgnoreCase(stageCode) ? CodeType.AR : CodeType.HC;
        return nextCode(type);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateWarrantyTicketCode() {
        return nextCode(CodeType.WT);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateWarrantyRequestCode() {
        return nextCode(CodeType.WR);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public String generateTemporaryDealerCode() {
        int updated = entityManager.createNativeQuery("""
                UPDATE code_sequence
                SET last_seq = last_seq + 1
                WHERE code_type = 'DEALER_TMP'
                  AND period = '0000'
                  AND last_seq < 99999
                """).executeUpdate();

        if (updated != 1) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }

        return String.format(Locale.ROOT, "TMP%05d", readTemporaryDealerSequence());
    }

    @Override
    @Transactional(readOnly = true)
    public String previewTemporaryDealerCode() {
        int lastSequence = readTemporaryDealerSequence();
        if (lastSequence >= 99999) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }
        return String.format(Locale.ROOT, "TMP%05d", lastSequence + 1);
    }

    private int readTemporaryDealerSequence() {
        Number sequence = (Number) entityManager.createNativeQuery("""
                SELECT last_seq
                FROM code_sequence
                WHERE code_type = 'DEALER_TMP' AND period = '0000'
                """).getSingleResult();

        return sequence.intValue();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateJobNo() {
        return "J-" + nextPeriodSeq(CodeType.ORDER);
    }
}
