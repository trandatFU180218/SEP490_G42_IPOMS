package vn.ipoms.service.approval;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestListItemResponse;

public interface ApprovalRequestQueryService {

    /** Lists discount approval requests of a dealer assigned to the signed-in Sales user. */
    PageResponse<ApprovalRequestListItemResponse> getDealerDiscountRequests(
            Long dealerId, Pageable pageable);
}
