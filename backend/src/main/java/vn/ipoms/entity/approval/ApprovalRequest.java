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
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Director approval (DR-25). Exactly one target is set, matching request_type:
 * NEW_DEALER_TERMS -> dealer, ORDER_DISCOUNT -> rxOrder, WARRANTY_PRICE -> warrantyRequest.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "approval_request",
        uniqueConstraints = @UniqueConstraint(name = "uq_approval_request_code", columnNames = "request_code"),
        indexes = @Index(name = "idx_approval_request_status", columnList = "status, requested_at"))
public class ApprovalRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "request_code", nullable = false, length = 20)
    private String requestCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 20)
    private ApprovalRequestType requestType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_id")
    private Dealer dealer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rx_order_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private RxOrder rxOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warranty_request_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private WarrantyRequest warrantyRequest;

    /** Discount % or price per eye. */
    @Column(name = "requested_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal requestedValue;

    /** Permitted maximum at request time. */
    @Column(name = "permitted_value", precision = 15, scale = 2)
    private BigDecimal permittedValue;

    /** Frozen previous default discount for a DEALER_DISCOUNT request (GBR-DR-09). */
    @Column(name = "current_discount_pct", precision = 5, scale = 2)
    private BigDecimal currentDiscountPct;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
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
