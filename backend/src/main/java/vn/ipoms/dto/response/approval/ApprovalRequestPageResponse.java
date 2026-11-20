package vn.ipoms.dto.response.approval;

import java.util.List;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.entity.enums.ApprovalRequestType;

/** Director approval page plus the pending count of each request type. */
public record ApprovalRequestPageResponse(
        List<ApprovalRequestResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last,
        List<PendingByType> pendingByType) {

    public static ApprovalRequestPageResponse of(PageResponse<ApprovalRequestResponse> page,
            List<PendingByType> pendingByType) {
        return new ApprovalRequestPageResponse(page.content(), page.page(), page.size(),
                page.totalElements(), page.totalPages(), page.last(), pendingByType);
    }

    public record PendingByType(ApprovalRequestType type, long count) { }
}
