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

import java.math.BigDecimal;

/**
 * Compatibility rule of a service; a service without rules fits all lenses (SC-08).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "service_rule")
public class ServiceRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "additional_service_id", nullable = false)
    private AdditionalService additionalService;

    /** NULL = all lens types. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lens_type_id")
    private LensType lensType;

    @Column(name = "min_index_value", precision = 3, scale = 2)
    private BigDecimal minIndexValue;

    @Builder.Default
    @Column(name = "photochromic_allowed", nullable = false)
    private boolean photochromicAllowed = true;

    @Column(name = "photochromic_required", nullable = false)
    private boolean photochromicRequired;

    @Builder.Default
    @Column(name = "tint_allowed", nullable = false)
    private boolean tintAllowed = true;
}
