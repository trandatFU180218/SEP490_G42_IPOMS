package vn.ipoms.service.common.impl;

<<<<<<< HEAD
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.repository.common.CodeSequenceRepository;
import vn.ipoms.service.common.CodeGeneratorService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
=======
import java.time.format.DateTimeFormatter;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.common.CodeSequence;
import vn.ipoms.entity.common.CodeSequenceId;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.repository.common.CodeSequenceRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.util.DateTimeUtils;
>>>>>>> develop

@Service
@RequiredArgsConstructor
public class CodeGeneratorServiceImpl implements CodeGeneratorService {

    private final CodeSequenceRepository codeSequenceRepository;

<<<<<<< HEAD
    private static final DateTimeFormatter YYMM = DateTimeFormatter.ofPattern("yyMM");
    private static final DateTimeFormatter YYMMDD = DateTimeFormatter.ofPattern("yyMMdd");

    @Override
    @Transactional
    public String generateShipmentNo() {
        String period = LocalDate.now().format(YYMM);
        long seq = getNextSequence("SH", period);
        return String.format("SH-%s-%03d", period, seq);
    }

    @Override
    @Transactional
    public String generateCoatingBatchCode(String stageCode) {
        String prefix = "AR".equalsIgnoreCase(stageCode) ? "AR" : "HC";
        String period = LocalDate.now().format(YYMMDD);
        long seq = getNextSequence(prefix, period);
        return String.format("%s-%s-%02d", prefix, period, seq);
    }

    @Override
    @Transactional
    public String generateWarrantyTicketCode() {
        String period = LocalDate.now().format(YYMM);
        long seq = getNextSequence("WT", period);
        return String.format("WT-%s-%03d", period, seq);
    }

    @Override
    @Transactional
    public String generateWarrantyRequestCode() {
        String period = LocalDate.now().format(YYMM);
        long seq = getNextSequence("WR", period);
        return String.format("WR-%s-%03d", period, seq);
    }

    @Override
    @Transactional
    public String generateJobNo() {
        String period = LocalDate.now().format(YYMM);
        long seq = getNextSequence("ORDER", period);
        return String.format("J-%05d", seq);
    }

    private long getNextSequence(String codeType, String period) {
        codeSequenceRepository.incrementSequence(codeType, period);
        Long lastId = codeSequenceRepository.getLastInsertedId();
        return (lastId != null) ? lastId : 1L;
=======
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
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
    @Transactional(propagation = Propagation.MANDATORY)
    public String nextCode(CodeType type) {
        return type.getPrefix() + "-" + nextPeriodSeq(type);
>>>>>>> develop
    }
}
