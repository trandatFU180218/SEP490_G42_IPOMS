package vn.ipoms.service.approval;

import vn.ipoms.dto.request.approval.CreateDealerDiscountRequest;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.approval.ApprovalRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.request.approval.ReviewApprovalRequest;
import vn.ipoms.dto.response.approval.ApprovalRequestResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestPageResponse;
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

    ApprovalRequestPageResponse getRequests(ApprovalRequestFilter filter, Pageable pageable);
    ApprovalRequestResponse createDealerDiscountRequest(CreateDealerDiscountRequest request);
    ApprovalRequestResponse getRequest(Long id);
    ApprovalRequestResponse approve(Long id, ReviewApprovalRequest request);
    ApprovalRequestResponse reject(Long id, RejectRequest request);
}
