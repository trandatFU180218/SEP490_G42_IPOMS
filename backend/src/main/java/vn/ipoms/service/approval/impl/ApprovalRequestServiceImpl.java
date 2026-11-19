package vn.ipoms.service.approval.impl;

import java.math.BigDecimal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.service.common.CodeGeneratorService;

@Service
@RequiredArgsConstructor
public class ApprovalRequestServiceImpl implements ApprovalRequestService {

    private final ApprovalRequestRepository approvalRequestRepository;
    private final CodeGeneratorService codeGeneratorService;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void requestNewDealerTerms(
            Dealer dealer,
            BigDecimal requestedDiscount,
            BigDecimal permittedDiscount,
            String reason,
            User requestedBy) {
        approvalRequestRepository.save(ApprovalRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.AP))
                .requestType(ApprovalRequestType.NEW_DEALER_TERMS)
                .dealer(dealer)
                .requestedValue(requestedDiscount)
                .permittedValue(permittedDiscount)
                .reason(reason)
                .status(ApprovalStatus.PENDING)
                .requestedBy(requestedBy)
                .build());
    }
}
