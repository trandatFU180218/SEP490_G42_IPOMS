package vn.ipoms.dto.request.delivery;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;

public record DeliverySuccessRequest(
        @NotNull
        @PastOrPresent
        Instant deliveredAt) {
}
