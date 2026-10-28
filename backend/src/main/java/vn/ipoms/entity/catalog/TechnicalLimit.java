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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Producible SPH / CYL range for a refractive index + lens type; RX orders are validated
 * against it.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "technical_limit")
public class TechnicalLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idtechnical_limit")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "refractive_index_id", nullable = false)
    private RefractiveIndex refractiveIndex;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_type_id", nullable = false)
    private LensType lensType;

    @Column(name = "sph_min", nullable = false, precision = 5, scale = 2)
    private BigDecimal sphMin;

    @Column(name = "sph_max", nullable = false, precision = 5, scale = 2)
    private BigDecimal sphMax;

    @Column(name = "cyl_min", nullable = false, precision = 5, scale = 2)
    private BigDecimal cylMin;

    @Column(name = "cyl_max", nullable = false, precision = 5, scale = 2)
    private BigDecimal cylMax;

    @Column(name = "mcomp", nullable = false, precision = 5, scale = 2)
    private BigDecimal mcomp;

    /** iduser of the last editor. */
    @Column(name = "updated_by")
    private Long updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
