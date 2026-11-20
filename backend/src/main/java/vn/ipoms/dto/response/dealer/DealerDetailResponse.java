package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;

/** Dealer information for a Sales user assigned to the dealer. */
public record DealerDetailResponse(
        Long id,
        String dealerCode,
        DealerCodeStatus codeStatus,
        String dealerName,
        String taxCode,
        String address,
        String contactPerson,
        String phone,
        String email,
        DealerStatus status,
        boolean loginLocked,
        BigDecimal discountPercent,
        BigDecimal creditLimit,
        String salesName,
        String createdBy,
        LocalDateTime createdAt) {
}
