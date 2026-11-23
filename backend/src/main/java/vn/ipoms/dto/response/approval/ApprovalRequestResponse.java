package vn.ipoms.dto.response.approval;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Builder;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;

@Builder
public record ApprovalRequestResponse(
        Long id, String requestCode, ApprovalRequestType type, ApprovalStatus status,
        Target target, BigDecimal requestedValue, BigDecimal permittedValue, BigDecimal currentDiscountPct, String reason,
        UserRef requestedBy, LocalDateTime requestedAt, UserRef decidedBy,
        LocalDateTime decidedAt, String decisionNote, String closedReason, Integer version,
        DealerDetail dealerDetail, OrderDetail orderDetail, WarrantyDetail warrantyDetail,
        List<RecentDecision> recentDecisions) {

    public record Target(Long dealerId, String dealerCode, String dealerName,
                         Long orderId, String orderCode, boolean holdDiscount, boolean holdCredit,
                         Long warrantyRequestId, String warrantyRequestCode) { }
    public record UserRef(Long id, String username) { }
    public record BranchRef(Long id, String code, String name, String address, String status) { }
    public record DealerDetail(Long id, String code, String codeStatus, String name, String taxCode,
                               String address, String contactPerson, String phone, String email,
                               BigDecimal creditLimit, BigDecimal discountPercent,
                               List<BranchRef> branches, String businessLicenseUrl) { }
    public record ProductLine(Long id, String daisyCode, String productName, int quantity,
                              BigDecimal unitPrice, BigDecimal lineTotal) { }
    public record WarrantyDetail(Long warrantyRequestId, String warrantyRequestCode, String ticketCode,
                                 String originalOrderCode, List<String> eyes, String qcResult,
                                 BigDecimal standardPrice, BigDecimal requestedPrice) { }
    public record OrderDetail(Long id, String code, String branchName, LocalDateTime submittedAt,
                              List<ProductLine> products, BigDecimal retailTotal,
                              BigDecimal discountPercent, BigDecimal wholesaleTotal,
                              boolean holdDiscount, boolean holdCredit) { }
    public record RecentDecision(Long id, String requestCode, ApprovalRequestType type,
                                 ApprovalStatus status, LocalDateTime requestedAt,
                                 String decidedBy, LocalDateTime decidedAt, String decisionNote) { }
}
