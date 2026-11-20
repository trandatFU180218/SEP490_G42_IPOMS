package vn.ipoms.dto.request.finance;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotNull @Positive Long dealerId,
        @NotNull
        @DecimalMin("1")
        @DecimalMax("999999999999")
        @Digits(integer = 12, fraction = 0)
        BigDecimal amount,
        @Size(max = 255) String note,
        boolean confirmAboveDebt) {
}
