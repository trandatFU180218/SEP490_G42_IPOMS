package vn.ipoms.service.approval.impl;

import jakarta.persistence.criteria.JoinType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestListItemResponse;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.mapper.approval.ApprovalRequestMapper;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.service.approval.ApprovalRequestQueryService;
import vn.ipoms.service.dealer.DealerService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApprovalRequestQueryServiceImpl implements ApprovalRequestQueryService {

    private final ApprovalRequestRepository approvalRequestRepository;
    private final ApprovalRequestMapper approvalRequestMapper;
    private final DealerService dealerService;

    @Override
    public PageResponse<ApprovalRequestListItemResponse> getDealerDiscountRequests(
            Long dealerId, Pageable pageable) {
        dealerService.requireAssignedDealer(dealerId);

        // DEALER_DISCOUNT / NEW_DEALER_TERMS point at the dealer; ORDER_DISCOUNT only at the order, hence the left joins.
        Specification<ApprovalRequest> discountRequests = (root, query, cb) -> cb.and(
                cb.or(
                        cb.equal(root.join("dealer", JoinType.LEFT).get("id"), dealerId),
                        cb.equal(root.join("rxOrder", JoinType.LEFT).get("dealer").get("id"), dealerId)),
                root.get("requestType").in(
                        ApprovalRequestType.DEALER_DISCOUNT,
                        ApprovalRequestType.NEW_DEALER_TERMS,
                        ApprovalRequestType.ORDER_DISCOUNT));

        Pageable newestFirst = PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "requestedAt", "id"));

        return PageResponse.from(
                approvalRequestRepository.findAll(discountRequests, newestFirst),
                approvalRequestMapper::toListItem);
    }
}
