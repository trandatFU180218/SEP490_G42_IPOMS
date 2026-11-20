package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.util.List;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.entity.enums.PaymentRequestStatus;

/** Payment page plus totals over the complete filtered result, not only the current page. */
public record PaymentRequestPageResponse(
        List<PaymentRequestResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last,
        List<Summary> summary) {

    public static PaymentRequestPageResponse of(PageResponse<PaymentRequestResponse> page,
            List<Summary> summary) {
        return new PaymentRequestPageResponse(page.content(), page.page(), page.size(),
                page.totalElements(), page.totalPages(), page.last(), summary);
    }

    public record Summary(PaymentRequestStatus status, long count, BigDecimal amount) { }
}
