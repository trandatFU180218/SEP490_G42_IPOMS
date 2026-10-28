package vn.ipoms.entity.audit;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Snapshot of the audited rx_order columns at a revision. idrx_order is kept as a plain
 * value (no FK) so history survives even if the order row changes.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rx_order_aud")
public class RxOrderAud {

    @EmbeddedId
    private RxOrderAudId id;

    @MapsId("auditRevisionId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audit_revision_id")
    private AuditRevision auditRevision;

    /** 0 = insert, 1 = update, 2 = delete. */
    @Column(name = "revtype", nullable = false)
    private Short revtype;

    @Column(name = "order_status_id")
    private Long orderStatusId;

    @Column(name = "total", precision = 15, scale = 2)
    private BigDecimal total;

    @Column(name = "discount_percent", precision = 5, scale = 2)
    private BigDecimal discountPercent;

    @Column(name = "branch_id")
    private Long branchId;

    @Column(name = "_mod")
    private String mod;
}
