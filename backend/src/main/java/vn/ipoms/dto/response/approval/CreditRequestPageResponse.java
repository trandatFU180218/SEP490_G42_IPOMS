package vn.ipoms.dto.response.approval;

import java.util.List;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.entity.enums.CreditRequestType;

/** Credit-request page plus the pending count of each request type. */
public record CreditRequestPageResponse(
        List<CreditRequestResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last,
        List<PendingByType> pendingByType) {

    public static CreditRequestPageResponse of(PageResponse<CreditRequestResponse> page,
            List<PendingByType> pendingByType) {
        return new CreditRequestPageResponse(page.content(), page.page(), page.size(),
                page.totalElements(), page.totalPages(), page.last(), pendingByType);
    }

    public record PendingByType(CreditRequestType type, long count) { }
}
