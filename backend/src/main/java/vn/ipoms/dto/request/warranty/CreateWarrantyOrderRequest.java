package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.ipoms.entity.enums.DiscountInput;

import java.math.BigDecimal;

public record CreateWarrantyOrderRequest(
        @NotNull DiscountInput discountInput,
        @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 2)
        BigDecimal discountValue,
        @Size(max = 500) String note,
        boolean overLimitConfirmed,
        @Size(max = 500) String discountApprovalReason,
        boolean creditApprovalConfirmed) {
}
