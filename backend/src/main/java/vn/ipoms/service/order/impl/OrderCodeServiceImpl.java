package vn.ipoms.service.order.impl;

import java.time.format.DateTimeFormatter;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ipoms.entity.order.OrderCodeSequence;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.order.OrderCodeSequenceRepository;
import vn.ipoms.service.order.OrderCodeService;
import vn.ipoms.util.DateTimeUtils;

@Service
public class OrderCodeServiceImpl implements OrderCodeService {

    private static final DateTimeFormatter CODE_MONTH = DateTimeFormatter.ofPattern("yyMM");

    private final OrderCodeSequenceRepository orderCodeSequenceRepository;
    /** Creates the row of a new month in its own transaction (see ensurePeriodRow). */
    private final TransactionTemplate newTransaction;

    public OrderCodeServiceImpl(OrderCodeSequenceRepository orderCodeSequenceRepository,
                                PlatformTransactionManager transactionManager) {
        this.orderCodeSequenceRepository = orderCodeSequenceRepository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // TODO: the length of Seq is a system parameter (GBR-CM-16); fixed at 3 digits for now.

    @Override
    @Transactional
    public String nextOrderCode(String dealerCode, String branchCode, String sourceCode) {
        String period = DateTimeUtils.now().format(CODE_MONTH);
        OrderCodeSequence sequence = lockPeriod(period);
        sequence.setLastSeq(sequence.getLastSeq() + 1);

        StringBuilder code = new StringBuilder(dealerCode);
        if (branchCode != null) {
            code.append('_').append(branchCode);
        }
        if (sourceCode != null) {
            code.append('-').append(sourceCode);
        }
        return code.append('-').append(period)
                .append('-').append("%03d".formatted(sequence.getLastSeq()))
                .toString();
    }

    /**
     * The row must exist before it is locked: on MySQL, SELECT ... FOR UPDATE on a missing row
     * takes a gap lock that would block the insert of the new row.
     */
    private OrderCodeSequence lockPeriod(String period) {
        if (!orderCodeSequenceRepository.existsById(period)) {
            ensurePeriodRow(period);
        }
        return orderCodeSequenceRepository.findByPeriodForUpdate(period)
                .orElseThrow(() -> new ResourceNotFoundException("OrderCodeSequence", period));
    }

    /**
     * First order of the month. Runs in its own transaction so that a duplicate key (another
     * order created the row at the same time) does not mark the submission as rollback-only.
     */
    private void ensurePeriodRow(String period) {
        try {
            newTransaction.executeWithoutResult(status ->
                    orderCodeSequenceRepository.saveAndFlush(OrderCodeSequence.builder().period(period).build()));
        } catch (DataIntegrityViolationException alreadyCreated) {
            // The other order's row is used.
        }
    }
}
