package vn.ipoms.service.finance.impl;

import java.math.BigDecimal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.finance.CreditTransaction;
import vn.ipoms.entity.finance.DealerCredit;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.finance.CreditTransactionRepository;
import vn.ipoms.repository.finance.DealerCreditRepository;
import vn.ipoms.service.finance.CreditCheckResult;
import vn.ipoms.service.finance.DealerCreditService;

@Service
@RequiredArgsConstructor
public class DealerCreditServiceImpl implements DealerCreditService {

    private static final BigDecimal NEAR_LIMIT_PERCENT = BigDecimal.valueOf(80);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final String TYPE_ORDER_DEBIT = "ORDER_DEBIT";
    private static final String REF_RX_ORDER = "RX_ORDER";

    private final DealerCreditRepository dealerCreditRepository;
    private final CreditTransactionRepository creditTransactionRepository;

    // TODO: overdue debt also puts the order on hold (GBR-17); needs the debt import tables.

    @Override
    @Transactional
    public CreditCheckResult checkCredit(Long dealerId, BigDecimal orderAmount) {
        DealerCredit credit = lockCredit(dealerId);
        BigDecimal debtAfter = credit.getUsedAmount().add(orderAmount);
        if (debtAfter.compareTo(credit.getCreditLimit()) >= 0) {
            return CreditCheckResult.OVER_LIMIT;
        }
        boolean nearLimit = debtAfter.multiply(ONE_HUNDRED)
                .compareTo(credit.getCreditLimit().multiply(NEAR_LIMIT_PERCENT)) >= 0;
        return nearLimit ? CreditCheckResult.NEAR_LIMIT : CreditCheckResult.WITHIN_LIMIT;
    }

    @Override
    @Transactional
    public void deductForOrder(Long dealerId, BigDecimal orderAmount, Long orderId, Long userId) {
        DealerCredit credit = lockCredit(dealerId);
        credit.setUsedAmount(credit.getUsedAmount().add(orderAmount));
        credit.setAvailableAmount(credit.getCreditLimit().subtract(credit.getUsedAmount()));
        creditTransactionRepository.save(CreditTransaction.builder()
                .dealer(credit.getDealer())
                .transactionType(TYPE_ORDER_DEBIT)
                .amount(orderAmount)
                .balanceAfter(credit.getAvailableAmount())
                .refType(REF_RX_ORDER)
                .refId(orderId)
                .createdBy(userId)
                .build());
    }

    private DealerCredit lockCredit(Long dealerId) {
        return dealerCreditRepository.findByDealerIdForUpdate(dealerId)
                .orElseThrow(() -> new ResourceNotFoundException("DealerCredit of dealer", dealerId));
    }
}
