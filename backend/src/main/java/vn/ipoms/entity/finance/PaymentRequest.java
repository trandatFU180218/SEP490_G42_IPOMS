package vn.ipoms.entity.finance;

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
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.PaymentRequestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Payment by bank transfer: created by Sales, evidence submitted, confirmed by the Accountant
 * (UC-SL-07..10, UC-AC-08..10). Four-eyes rule: decided_by must differ from created_by.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "payment_request",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_payment_request_code", columnNames = "request_code"),
                @UniqueConstraint(name = "uq_payment_request_transfer", columnNames = "transfer_content")
        },
        indexes = {
                @Index(name = "idx_payment_request_dealer_status", columnList = "dealer_id, status"),
                @Index(name = "idx_payment_request_status_created", columnList = "status, created_at")
        })
public class PaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "request_code", nullable = false, length = 20)
    private String requestCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false)
    private Dealer dealer;

    @Column(name = "request_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal requestAmount;

    @Column(name = "transfer_content", nullable = false, length = 50)
    private String transferContent;

    @Column(name = "note")
    private String note;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentRequestStatus status = PaymentRequestStatus.WAITING_EVIDENCE;

    /** Debt snapshot shown to the Sales. */
    @Column(name = "debt_at_creation", nullable = false, precision = 15, scale = 0)
    private BigDecimal debtAtCreation;

    @Column(name = "evidence_submitted_at")
    private LocalDateTime evidenceSubmittedAt;

    @Column(name = "transfer_date")
    private LocalDate transferDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_submitted_by")
    private User evidenceSubmittedBy;

    @Column(name = "actual_amount", precision = 15, scale = 0)
    private BigDecimal actualAmount;

    @Column(name = "received_date")
    private LocalDate receivedDate;

    /** Unique among CONFIRMED requests (generated key in MySQL). */
    @Column(name = "bank_ref", length = 50)
    private String bankRef;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /** Sales who cancelled the request (GBR-SL-22, UC-SL-17). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by")
    private User cancelledBy;

    /** Required when CANCELLED (DB chk_payment_request_cancelled). */
    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
