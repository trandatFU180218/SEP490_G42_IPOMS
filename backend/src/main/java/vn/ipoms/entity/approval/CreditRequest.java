package vn.ipoms.entity.approval;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.order.RxOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Release an order held On Hold - Credit, or raise a credit limit; decided by the Accountant or
 * the Director (DR-21, UC-AC-07). At most one PENDING request per order and one PENDING
 * RAISE_LIMIT per dealer (generated keys in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "credit_request",
        uniqueConstraints = @UniqueConstraint(name = "uq_credit_request_code", columnNames = "request_code"),
        indexes = @Index(name = "idx_credit_request_status", columnList = "status, requested_at"))
public class CreditRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "request_code", nullable = false, length = 20)
    private String requestCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false)
    private Dealer dealer;

    /** Set only for RELEASE_HELD_ORDER. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rx_order_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private RxOrder rxOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 20)
    private CreditRequestType requestType;

    /** Required for RAISE_LIMIT. */
    @Column(name = "proposed_limit", precision = 15, scale = 0)
    private BigDecimal proposedLimit;

    /** Final limit selected by the reviewer; may differ from the proposal. */
    @Column(name = "approved_limit", precision = 15, scale = 0)
    private BigDecimal approvedLimit;

    @Column(name = "snap_credit_limit", nullable = false, precision = 15, scale = 0)
    private BigDecimal snapCreditLimit;

    @Column(name = "snap_current_debt", nullable = false, precision = 15, scale = 0)
    private BigDecimal snapCurrentDebt;

    @Column(name = "snap_credit_used", nullable = false, precision = 15, scale = 0)
    private BigDecimal snapCreditUsed;

    /** Open-order amount before the held order was included (GBR-CM-17 snapshot). */
    @Column(name = "snap_open_orders", nullable = false, precision = 15, scale = 0)
    private BigDecimal snapOpenOrders;

    /** Number of delivered orders already overdue when the request was created. */
    @Column(name = "snap_overdue_count", nullable = false)
    private Long snapOverdueCount;

    /** Remaining amount of the overdue orders when the request was created. */
    @Column(name = "snap_overdue_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal snapOverdueAmount;

    @Column(name = "reason", length = 500)
    private String reason;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    /** NULL = created by the system on submission. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by")
    private User requestedBy;

    @CreationTimestamp
    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    /** Required when REJECTED. */
    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
