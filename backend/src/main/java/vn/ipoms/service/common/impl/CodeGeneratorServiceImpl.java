package vn.ipoms.service.common.impl;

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

@Service
@RequiredArgsConstructor
public class CodeGeneratorServiceImpl implements CodeGeneratorService {

    private final CodeSequenceRepository codeSequenceRepository;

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
    @Transactional(propagation = Propagation.REQUIRED)
    public String generateJobNo() {
        return "J-" + nextPeriodSeq(CodeType.ORDER);
    }
}
