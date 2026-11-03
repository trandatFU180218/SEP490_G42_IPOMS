package vn.ipoms.entity.warranty;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.quality.DefectCode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Warranty claim on one delivered order item. QC confirms whether the defect is covered,
 * then a decision is made; a covered claim produces a replacement order (newRxOrder).
 * Tickets are soft-deleted (deleted / deletedBy / deletedAt / deleteReason).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "warranty_ticket")
public class WarrantyTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idwarranty_ticket")
    private Long id;

    @Column(name = "ticket_code", nullable = false, unique = true)
    private String ticketCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idwarranty_status", nullable = false)
    private WarrantyStatus warrantyStatus;

    /** Original order the claimed item belongs to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rx_order", nullable = false)
    private RxOrder rxOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item", nullable = false)
    private OrderItem orderItem;

    /** Replacement order; null until the claim is accepted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_rx_order")
    private RxOrder newRxOrder;

    /** Column is named iddefect_group but references defect_code. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "iddefect_group")
    private DefectCode defectCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "old_lens_status", nullable = false)
    private OldLensStatus oldLensStatus;

    /** Left / right / both eyes. */
    @Column(name = "eye", nullable = false)
    private String eye;

    /** How many times this item has been claimed, starting at 1. */
    @Column(name = "claim_number", nullable = false)
    private Integer claimNumber;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "warranty_end_date", nullable = false)
    private LocalDate warrantyEndDate;

    @Builder.Default
    @Column(name = "is_red_flag", nullable = false)
    private Boolean redFlag = false;

    @Column(name = "is_out_of_warranty", nullable = false)
    private Boolean outOfWarranty;

    /** QC verdict: true when the defect is covered by warranty. */
    @Column(name = "qc_covered")
    private Boolean qcCovered;

    /** QC employee who confirmed. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "qc_confirmed_by")
    private Employee qcConfirmedBy;

    @Column(name = "qc_confirmed_at")
    private LocalDateTime qcConfirmedAt;

    @Column(name = "fault_cause")
    private String faultCause;

    /** Employee who made the final decision. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private Employee decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    /** iduser of the creator. */
    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** iduser of the last editor. */
    @Column(name = "updated_by")
    private Long updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Builder.Default
    @Column(name = "is_deleted")
    private Boolean deleted = false;

    /** iduser who deleted the ticket. */
    @Column(name = "deleted_by")
    private Long deletedBy;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "delete_reason")
    private String deleteReason;

    @Builder.Default
    @OneToMany(mappedBy = "warrantyTicket", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<WarrantyTicketFile> files = new ArrayList<>();

    public void addFile(WarrantyTicketFile file) {
        files.add(file);
        file.setWarrantyTicket(this);
    }

    public void removeFile(WarrantyTicketFile file) {
        files.remove(file);
        file.setWarrantyTicket(null);
    }
}
