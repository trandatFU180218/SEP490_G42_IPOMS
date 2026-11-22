package vn.ipoms.entity.warranty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SQLRestriction;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.RxOrder;

import java.time.LocalDateTime;

/**
 * Warranty record of a delivered order, created at Success Delivery or by CS/Lab
 * (UC-CS-03, UC-CS-04). End date = delivered date + 12 months, not stored.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "warranty_ticket", uniqueConstraints = {
        @UniqueConstraint(name = "uq_warranty_ticket_code", columnNames = "ticket_code")
})
@SQLRestriction("deleted_at IS NULL")
public class WarrantyTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "ticket_code", nullable = false, length = 20)
    private String ticketCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rx_order_id", nullable = false)
    private RxOrder rxOrder;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private WarrantyTicketSource source = WarrantyTicketSource.AUTO;

    /** NULL = system; required for MANUAL. */
    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private Long deletedBy;

    @Column(name = "delete_reason", length = 255)
    private String deleteReason;
}
