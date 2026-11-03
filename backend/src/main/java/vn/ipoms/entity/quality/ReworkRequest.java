package vn.ipoms.entity.quality;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.time.LocalDate;

/**
 * Request to re-produce a defective order item; the original item history is kept.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rework_request_for_order_item")
public class ReworkRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idrework_request")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "priority_request_rw_id", nullable = false)
    private PriorityRequestRw priority;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "status_request_rw_id", nullable = false)
    private StatusRequestRw status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_by")
    private Employee responsibleBy;

    /** Source warranty claim; null when the rework comes from a QC fail in production. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warranty_ticket_id")
    private WarrantyTicket warrantyTicket;

    @Column(name = "scrap_causes")
    private String scrapCauses;

    @Column(name = "defects")
    private String defects;

    @Column(name = "schedule_reproduction")
    private LocalDate scheduleReproduction;
}
