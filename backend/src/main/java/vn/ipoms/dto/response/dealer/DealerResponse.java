package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;

/** Dealer information shown in the order form (search result of a Sales, or GET /dealers/me). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DealerResponse {

    private Long id;

    private String dealerCode;

    private DealerCodeStatus codeStatus;

    /** UC-AC-14: username of the account that verified the code; null when not verified or verified before init-db 18. */
    private String verifiedBy;

    /** UC-AC-14: time the code was verified; null like verifiedBy. */
    private LocalDateTime verifiedAt;

    private String name;

    /** Shown so the user sees early that it is missing; submission requires it (MSG-CM-05). */
    private String taxCode;

    private String address;
    private String discountNote;
    private String businessLicenseUrl;

    private String phone;

    private String email;

    private String contactPerson;

    /** Discount the order form proposes for a Sales order. */
    private BigDecimal defaultDiscountPct;

    /**
     * Employee code of the current Sales in charge, filled in GET /dealers/me so the order form can
     * send it back as salesEmployeeCode; null when none is assigned or the Sales is inactive.
     */
    private String salesEmployeeCode;

    private String salesName;

    private Long salesEmployeeId;

    private DealerStatus status;

    private BigDecimal creditLimit;

    private Integer paymentTermDays;

    private String debtNote;

    private BigDecimal currentDebt;

    private BigDecimal openOrders;

    private BigDecimal creditUsed;

    private BigDecimal availableCredit;

    private BigDecimal prepayment;

    private BigDecimal pendingPayments;

    private Long overdueCount;

    private Long dueSoonCount;

    private BigDecimal dueSoonAmount;

    private BigDecimal overdueAmount;

    private CreditStatusResponse.CreditStatus creditStatus;

    private Long branchCount;

    private String createdBy;

    private LocalDateTime createdAt;

    private List<SalesAssignmentResponse> salesAssignments;

    private List<HistoryEntry> history;

    private Integer version;

    /** Only on Update Dealer Credit Terms after a limit increase: orders auto-released (GBR-AC-16, MSG-AC-42). */
    private List<String> releasedOrderCodes;

    public record SalesAssignmentResponse(Long salesEmployeeId, String employeeCode,
                                          String salesName, LocalDateTime startedAt,
                                          LocalDateTime endedAt, String reason,
                                          String assignedBy, Long id) { }

    public record HistoryEntry(LocalDateTime at, String by, String action, String field,
                               String oldValue, String newValue, String reason) { }
}
