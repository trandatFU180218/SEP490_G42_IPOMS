package vn.ipoms.dto.request.delivery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeliveryFailRequest(
        @NotBlank
        @Size(max = 255)
        String reason) {
}
