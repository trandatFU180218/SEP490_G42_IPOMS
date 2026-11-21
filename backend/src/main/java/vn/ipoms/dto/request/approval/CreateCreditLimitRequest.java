package vn.ipoms.dto.request.approval;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateCreditLimitRequest(
        @NotBlank @Pattern(regexp = "RAISE_LIMIT") String requestType,
        @NotNull @Positive Long dealerId,
        @NotNull @Positive @Digits(integer = 15, fraction = 0) BigDecimal proposedLimit,
        @NotBlank @Size(max = 500) String reason) {
}
