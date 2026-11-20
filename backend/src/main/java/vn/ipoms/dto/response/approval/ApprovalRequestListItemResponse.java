package vn.ipoms.dto.response.approval;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;

/** Discount approval request row for the Sales dealer detail. */
public record ApprovalRequestListItemResponse(
        Long id,
        String requestCode,
        ApprovalRequestType type,
        BigDecimal requestedDiscount,
        ApprovalStatus status,
        LocalDateTime requestedAt) {
}
