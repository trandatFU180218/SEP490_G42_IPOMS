package vn.ipoms.dto.response.warranty;

import java.time.LocalDateTime;

public record WarrantyTicketRowResponse(
        Long id,
        String ticketCode,
        Long orderId,
        String orderCode,
        String dealerName,
        String branchName,
        LocalDateTime deliveredAt,
        LocalDateTime validUntil,
        long newRequestCount,
        boolean hasOngoingRequest,
        String createdBy,
        LocalDateTime createdAt) {
}
