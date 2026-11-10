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
 * Lens product, described by its attribute lookups (coating, type, design, index, material...).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lens")
public class Lens {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idlens")
    private Long id;

    @Column(name = "name_daisy", nullable = false)
    private String nameDaisy;

    @Column(name = "name_lw", nullable = false)
    private String nameLw;

    @Column(name = "brand")
    private String brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coating_id", nullable = false)
    private Coating coating;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lens_color_id")
    private LensColor lensColor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changing_color_and_polarx_id")
    private ChangingColorAndPolarx changingColorAndPolarx;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_type_id", nullable = false)
    private LensType lensType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_design_id", nullable = false)
    private LensDesign lensDesign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visual_priority_id")
    private VisualPriority visualPriority;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "refractive_index_id", nullable = false)
    private RefractiveIndex refractiveIndex;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_material_id", nullable = false)
    private LensMaterial lensMaterial;

    @Column(name = "unit_price_pair", precision = 15, scale = 2)
    private BigDecimal unitPricePair;

    @Column(name = "unit_price_single", precision = 15, scale = 2)
    private BigDecimal unitPriceSingle;
}
