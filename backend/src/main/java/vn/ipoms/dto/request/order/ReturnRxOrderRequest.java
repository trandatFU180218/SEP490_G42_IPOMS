package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReturnRxOrderRequest(
        @NotBlank
        @Size(max = 255)
        String reason) {
}
