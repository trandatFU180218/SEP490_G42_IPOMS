package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import vn.ipoms.entity.enums.WarrantyEye;

public record CreateWarrantyRequest(
        @NotNull @Positive Long orderId,
        @NotNull @Positive Long itemId,
        @NotNull WarrantyEye eye,
        @NotBlank @Size(max = 100) String defectGroup,
        @NotBlank @Size(max = 255) String description,
        @NotNull Boolean oldLensReturn) {
}
