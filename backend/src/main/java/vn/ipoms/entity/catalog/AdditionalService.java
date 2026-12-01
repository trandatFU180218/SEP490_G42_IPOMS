package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.experimental.SuperBuilder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.TintType;
import vn.ipoms.entity.BaseEntity;

import java.math.BigDecimal;

/**
 * Additional service with its current price (UC-SA-10). At most one ACTIVE service is
 * mandatory over the technical limit (generated key in MySQL).
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "additional_service", uniqueConstraints = {
        @UniqueConstraint(name = "uq_additional_service_code", columnNames = "service_code"),
        @UniqueConstraint(name = "uq_additional_service_name", columnNames = "name")
})
public class AdditionalService extends BaseEntity {

    /** Six digits. */
    @Column(name = "service_code", nullable = false, length = 6)
    private String serviceCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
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

    @Enumerated(EnumType.STRING)
    @Column(name = "tint_type", length = 20)
    private TintType tintType;

    @Column(name = "note")
    private String note;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ActiveStatus status = ActiveStatus.ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
