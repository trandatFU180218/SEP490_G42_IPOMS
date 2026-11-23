package vn.ipoms.service.approval.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.service.approval.StaleRequestCloser;

@Service
@RequiredArgsConstructor
public class StaleRequestCloserImpl implements StaleRequestCloser {
    private final CreditRequestRepository creditRequestRepository;
    private final ApprovalRequestRepository approvalRequestRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void closeCreditRequest(Long id) {
        creditRequestRepository.findById(id).ifPresent(request -> {
            if (request.getStatus() == ApprovalStatus.PENDING) {
                request.setStatus(ApprovalStatus.CLOSED);
                request.setDecisionNote(
                        "The order is no longer eligible for credit release.");
                creditRequestRepository.saveAndFlush(request);
            }
        });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void closeApprovalRequest(Long id) {
        approvalRequestRepository.findById(id).ifPresent(request -> {
            if (request.getStatus() == ApprovalStatus.PENDING) {
                request.setStatus(ApprovalStatus.CLOSED);
                if (request.getRequestType() == ApprovalRequestType.DEALER_DISCOUNT) {
                    request.setDecisionNote(
                            "The dealer is no longer eligible for a discount change.");
                }
                approvalRequestRepository.saveAndFlush(request);
            }
        });
    }
}
