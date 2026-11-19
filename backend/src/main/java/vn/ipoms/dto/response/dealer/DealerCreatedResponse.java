package vn.ipoms.dto.response.dealer;

import vn.ipoms.entity.enums.DealerStatus;

/** Dealer information returned after creating a head-office account. */
public record DealerCreatedResponse(
        Long id,
        String dealerCode,
        String email,
        DealerStatus status) {
}
