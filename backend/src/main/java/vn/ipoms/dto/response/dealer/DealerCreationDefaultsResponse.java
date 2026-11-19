package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;

/** Read-only defaults shown on the dealer creation form. */
public record DealerCreationDefaultsResponse(
        BigDecimal defaultCreditLimit,
        int defaultPaymentTermDays,
        BigDecimal maxDiscountPercent) {
}
