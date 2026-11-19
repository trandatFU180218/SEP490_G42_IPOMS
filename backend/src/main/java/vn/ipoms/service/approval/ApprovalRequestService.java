package vn.ipoms.service.approval;

import java.math.BigDecimal;

import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;

public interface ApprovalRequestService {

    /** Records a pending approval request for a new dealer's above-limit discount. */
    void requestNewDealerTerms(
            Dealer dealer,
            BigDecimal requestedDiscount,
            BigDecimal permittedDiscount,
            String reason,
            User requestedBy);
}
