package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import vn.ipoms.entity.enums.WarrantyEye;

import java.util.List;

public record UpdateWarrantyRequest(
        @NotNull @PositiveOrZero Integer version,
        @Positive Long itemId,
        WarrantyEye eye,
        @Size(max = 100) String defectGroup,
        @Size(max = 255) String description,
        @Size(max = 255) String appendNote,
        List<@NotNull @Positive Long> removeMediaIds) {
}
