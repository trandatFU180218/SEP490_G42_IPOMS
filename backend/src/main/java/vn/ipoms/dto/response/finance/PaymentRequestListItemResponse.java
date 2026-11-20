package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import vn.ipoms.entity.enums.PaymentRequestStatus;

public record PaymentRequestListItemResponse(
        Long id,
        String requestCode,
        String dealerCode,
        String dealerName,
        BigDecimal amount,
        LocalDateTime createdAt,
        PaymentRequestStatus status,
        LocalDateTime evidenceSubmittedAt,
        BigDecimal confirmedAmount) {
}
