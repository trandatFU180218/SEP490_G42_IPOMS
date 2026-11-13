package vn.ipoms.entity.production;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.time.LocalDateTime;

/**
 * One production attempt of an order item under a LensWare JOB: original, remake or warranty
 * remake. A job_no is unique among active jobs (generated key in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "production_job",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_production_job_attempt", columnNames = {"order_item_id", "attempt_no"}),
                @UniqueConstraint(name = "uq_production_job_warranty", columnNames = "warranty_request_id")
        },
        indexes = @Index(name = "idx_production_job_no", columnList = "job_no"))
public class ProductionJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    /** LensWare JOB number. */
    @Column(name = "job_no", nullable = false, length = 20)
    private String jobNo;

    @Builder.Default
    @Column(name = "attempt_no", nullable = false)
    private Integer attemptNo = 1;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "attempt_type", nullable = false, length = 20)
    private AttemptType attemptType = AttemptType.ORIGINAL;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_route_id", nullable = false)
    private ProductionRoute productionRoute;

    /** Job this attempt remakes. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_job_id")
    private ProductionJob parentJob;

    /** Required for WARRANTY_REMAKE. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warranty_request_id")
    private WarrantyRequest warrantyRequest;

    @Builder.Default
    @Column(name = "job_active", nullable = false)
    private boolean jobActive = true;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProductionJobStatus status = ProductionJobStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "approved_by", nullable = false)
    private User approvedBy;

    @CreationTimestamp
    @Column(name = "approved_at", nullable = false, updatable = false)
    private LocalDateTime approvedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
