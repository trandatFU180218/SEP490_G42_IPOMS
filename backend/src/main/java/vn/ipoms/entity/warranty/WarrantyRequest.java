package vn.ipoms.entity.warranty;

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
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyPriceType;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.quality.DefectGroup;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Claim on a lens of a delivered order (Table 2.12): requestStatus + processingStatus.
 * processingStatus is set only when ACCEPTED; one open claim per (item, eye) (generated key in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "warranty_request",
        uniqueConstraints = @UniqueConstraint(name = "uq_warranty_request_code", columnNames = "request_code"),
        indexes = @Index(name = "idx_warranty_request_status", columnList = "request_status, processing_status"))
public class WarrantyRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "request_code", nullable = false, length = 20)
    private String requestCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "eye", nullable = false, length = 4)
    private WarrantyEye eye;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "defect_group_id", nullable = false)
    private DefectGroup defectGroup;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    /** Internal CS/Lab note; must not alter the dealer's submitted description. */
    @Column(name = "cs_note", length = 255)
    private String csNote;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "old_lens_status", nullable = false, length = 20)
    private OldLensStatus oldLensStatus = OldLensStatus.NOT_SENT;

    /** UC-QC-05 step 4.1: why QC asked for the physical lens (shown to CS). */
    @Column(name = "physical_lens_reason", length = 500)
    private String physicalLensReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "physical_lens_requested_by")
    private User physicalLensRequestedBy;

    @Column(name = "physical_lens_requested_at")
    private LocalDateTime physicalLensRequestedAt;

    /** UC-CS-06 step 7.1: the CS employee and time that recorded "Received at lab". */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "old_lens_received_by")
    private User oldLensReceivedBy;

    @Column(name = "old_lens_received_at")
    private LocalDateTime oldLensReceivedAt;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "request_status", nullable = false, length = 20)
    private WarrantyRequestStatus requestStatus = WarrantyRequestStatus.SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", length = 20)
    private WarrantyProcessingStatus processingStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "warranty_result", length = 20)
    private WarrantyResult warrantyResult;

    /** Required when REJECTED_BY_CS. */
    @Column(name = "cs_reject_reason")
    private String csRejectReason;

    @Column(name = "qc_conclusion", length = 500)
    private String qcConclusion;

    @Column(name = "fault_attribution", length = 20)
    private String faultAttribution;

    @Builder.Default
    @Column(name = "agreed_with_lab_leader", nullable = false)
    private boolean agreedWithLabLeader = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "qc_by")
    private Employee qcBy;

    @Column(name = "qc_at")
    private LocalDateTime qcAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_type", length = 15)
    private WarrantyPriceType priceType;

    /** Required (> 0) when priceType is set. */
    @Column(name = "price_per_eye", precision = 15, scale = 0)
    private BigDecimal pricePerEye;

    @Column(name = "dealer_agreed_at")
    private LocalDateTime dealerAgreedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @CreationTimestamp
    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "received_by")
    private User receivedBy;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    /** Required when IN_PRODUCTION. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "released_by")
    private User releasedBy;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "close_reason")
    private String closeReason;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
