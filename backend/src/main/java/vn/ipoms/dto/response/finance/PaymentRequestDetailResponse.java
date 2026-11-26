package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.entity.enums.PaymentRequestStatus;

public record PaymentRequestDetailResponse(
        Long id,
        String requestCode,
        Long dealerId,
        String dealerCode,
        String dealerName,
        BigDecimal amount,
        BigDecimal debtAtCreation,
        String note,
        String transferContent,
        PaymentRequestStatus status,
        String createdBy,
        LocalDateTime createdAt,
        BankAccount bankAccount,
        LocalDateTime evidenceSubmittedAt,
        List<EvidenceFile> evidenceFiles,
        BigDecimal confirmedAmount,
        LocalDate receivedDate,
        String confirmedBy,
        LocalDateTime confirmedAt,
        String rejectedBy,
        LocalDateTime rejectedAt,
        String rejectReason,
        LocalDateTime cancelledAt,
        /** Cancelled only (GBR-SL-22): Sales who cancelled and the reason. */
        String cancelledBy,
        String cancelReason) {

    public record EvidenceFile(
            Long id,
            String fileName,
            String mimeType,
            Integer fileSize) {
    }
}
