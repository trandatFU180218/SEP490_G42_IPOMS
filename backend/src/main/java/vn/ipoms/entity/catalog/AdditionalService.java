package vn.ipoms.entity.catalog;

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
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.PriceUnit;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Additional service with its current price (UC-SA-10). At most one ACTIVE service is
 * mandatory over the technical limit (generated key in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "additional_service", uniqueConstraints = {
        @UniqueConstraint(name = "uq_additional_service_code", columnNames = "service_code"),
        @UniqueConstraint(name = "uq_additional_service_name", columnNames = "name")
})
public class AdditionalService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** Six digits. */
    @Column(name = "service_code", nullable = false, length = 6)
    private String serviceCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_group_id", nullable = false)
    private ServiceGroup serviceGroup;

    @Column(name = "retail_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal retailPrice;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "price_unit", nullable = false, length = 10)
    private PriceUnit priceUnit = PriceUnit.PAIR;

    @Builder.Default
    @Column(name = "is_mandatory_over_limit", nullable = false)
    private boolean mandatoryOverLimit = false;

    /**
     * Mirror coating service: an order line that picks it needs a mirror colour at submission.
     * Several services may carry it (unlike mandatoryOverLimit).
     */
    @Builder.Default
    @Column(name = "is_mirror_coating", nullable = false)
    private boolean mirrorCoating = false;

    @Column(name = "note")
    private String note;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ActiveStatus status = ActiveStatus.ACTIVE;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
