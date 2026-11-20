package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Producible range per lens type x index (V.3.1); lensDesign is set only for Smart Thin rows
 * (V5, UC-SA-09). One active row per (type, index, design) (generated keys in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "technical_limit")
public class TechnicalLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @JoinColumn(name = "lens_type_id", nullable = false)
    private LensType lensType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @JoinColumn(name = "refractive_index_id", nullable = false)
    private RefractiveIndex refractiveIndex;

    /** NULL = all designs. */
    @ManyToOne(fetch = FetchType.LAZY)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @JoinColumn(name = "lens_design_id")
    private LensDesign lensDesign;

    @Column(name = "sph_min", nullable = false, precision = 5, scale = 2)
    private BigDecimal sphMin;

    @Column(name = "sph_max", nullable = false, precision = 5, scale = 2)
    private BigDecimal sphMax;

    @Column(name = "cyl_min", nullable = false, precision = 5, scale = 2)
    private BigDecimal cylMin;

    @Builder.Default
    @Column(name = "cyl_max", nullable = false, precision = 5, scale = 2)
    private BigDecimal cylMax = BigDecimal.ZERO;

    /** |SPH| + |CYL| must not exceed this value. */
    @Column(name = "mcomp", nullable = false, precision = 5, scale = 2)
    private BigDecimal mcomp;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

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
