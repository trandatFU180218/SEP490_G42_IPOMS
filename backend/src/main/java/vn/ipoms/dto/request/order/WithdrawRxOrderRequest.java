package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * UC-DE-13 step 3.2: the entrant gives up a returned order.
 *
 * @param version version of the order the user is looking at; a different one is refused (409 STALE_DATA)
 */
public record WithdrawRxOrderRequest(
        @NotBlank(message = "The reason field is required.")
        @Size(max = 255)
        String reason,
        Integer version) {
}
