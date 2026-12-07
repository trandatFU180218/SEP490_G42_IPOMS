package vn.ipoms.dto.response.approval;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;

@Builder(toBuilder = true)
public record CreditRequestResponse(
        Long id,
        String requestCode,
        CreditRequestType type,
        ApprovalStatus status,
        DealerRef dealer,
        OrderRef heldOrder,
        BigDecimal proposedLimit,
        BigDecimal approvedLimit,
        Snapshot snapshot,
        Snapshot current,
        BigDecimal pendingPayments,
        List<AttachmentRef> attachments,
        String reason,
        UserRef requestedBy,
        LocalDateTime requestedAt,
        UserRef decidedBy,
        LocalDateTime decidedAt,
        String decisionNote,
        String closedReason,
        String salesName,
        boolean dealerOverdue,
        List<RecentDecision> recentDecisions,
        Integer version,
        /** Only on approve of RAISE_LIMIT: orders auto-released from On Hold - Credit by the new limit (MSG-AC-42). */
        List<String> releasedOrderCodes) {

    public record DealerRef(Long id, String code, String name) { }
    public record OrderRef(Long id, String code, BigDecimal total,
                           boolean holdCredit, boolean holdDiscount, String status,
                           List<String> holdReasons, String branchName,
                           LocalDateTime submittedAt, long pairCount) { }
    public record Snapshot(BigDecimal creditLimit, BigDecimal currentDebt,
                           BigDecimal openOrders, BigDecimal creditUsed,
                           BigDecimal availableCredit, long overdueCount,
                           BigDecimal overdueAmount) { }
    public record RecentDecision(Long id, String requestCode, CreditRequestType type,
                                 ApprovalStatus status, LocalDateTime requestedAt,
                                 String decidedBy, LocalDateTime decidedAt,
                                 String decisionNote) { }
    public record AttachmentRef(Long id, String fileName, String mimeType,
                                Integer fileSize, LocalDateTime uploadedAt, String url) { }
    public record UserRef(Long id, String username) { }
}
