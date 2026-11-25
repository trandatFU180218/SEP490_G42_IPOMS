package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record DeclineChargeableWarrantyRequest(
        @NotNull @PositiveOrZero Integer version,
        @NotBlank @Size(max = 255) String reason) {
}
