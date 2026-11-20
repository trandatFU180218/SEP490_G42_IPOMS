package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.entity.enums.PaymentRequestStatus;

public record PaymentRequestPageResponse(
        @JsonUnwrapped PageResponse<PaymentRequestListItemResponse> page,
        List<StatusSummary> summary) {

    public record StatusSummary(
            PaymentRequestStatus status,
            long count,
            BigDecimal amount) {
    }
}
