package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.entity.enums.PaymentRequestStatus;

/** Complete payment contract used by the Accountant list, detail and reconciliation screens. */
@Builder(toBuilder = true)
public record PaymentRequestResponse(
        Long id,
        String requestCode,
        Long dealerId,
        String dealerCode,
        String dealerName,
        BigDecimal amount,
        String transferContent,
        BankAccount bankAccount,
        String note,
        PaymentRequestStatus status,
        String dealerStatus,
        String salesName,
        String salesPhone,
        String createdBy,
        Long createdById,
        LocalDateTime createdAt,
        BigDecimal debtAtCreation,
        LocalDateTime evidenceSubmittedAt,
        BigDecimal confirmedAmount,
        LocalDate receivedDate,
        String bankRef,
        String confirmedBy,
        LocalDateTime confirmedAt,
        String rejectReason,
        String cancelledBy,
        LocalDateTime cancelledAt,
        String cancelReason,
        boolean canDecide,
        List<Evidence> evidences,
        List<Allocation> allocations,
        BigDecimal unallocated,
        Integer version,
        /** Only on confirm: orders auto-released from On Hold - Credit (GBR-AC-16, MSG-AC-42). */
        List<String> releasedOrderCodes,
        /** Only on confirm (UC-AC-10 Alt 8.2): overdue orders this payment paid off, with the amount allocated to each. */
        List<Allocation> overduePaidOrders) {

    public record Evidence(
            Long id,
            String submittedBy,
            LocalDateTime submittedAt,
            LocalDate transferDate,
            String bankReference,
            String note,
            List<EvidenceFile> files,
            String rejectedBy,
            LocalDateTime rejectedAt,
            String rejectReason) { }

    public record EvidenceFile(Long id, String name, String type, String url) { }

    public record Allocation(Long rxOrderId, String orderCode, BigDecimal amount) { }
}
