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
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.BaseEntity;

import java.math.BigDecimal;

/**
 * Finished RX lens (SKU) that dealers can order. Current prices live here; a NULL price is
 * shown as 'x' (not sold that way).
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "lens_product", uniqueConstraints =
        @UniqueConstraint(name = "uq_lens_product_daisy_code", columnNames = "daisy_code"))
public class LensProduct extends BaseEntity {

    @Column(name = "daisy_code", nullable = false, length = 30)
    private String daisyCode;

    @Column(name = "name_daisy", nullable = false, length = 150)
    private String nameDaisy;

    /**
     * LensWare code from the catalog column 'Ten ghep LW' (LW code 1 + 2 + 3, e.g. PV5UWW).
     * Not copied to the order: read through orderItem.lensProduct when the Lab Leader enters
     * the order in LensWare.
     */
    @Column(name = "lw_code", length = 20)
    private String lwCode;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private Brand brand;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_type_id", nullable = false)
    private LensType lensType;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_design_id", nullable = false)
    private LensDesign lensDesign;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vision_zone_id", nullable = false)
    private VisionZone visionZone;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "refractive_index_id", nullable = false)
    private RefractiveIndex refractiveIndex;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_material_id", nullable = false)
    private LensMaterial lensMaterial;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coating_id", nullable = false)
    private Coating coating;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lens_color_id")
    private LensColor lensColor;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "color_feature_id")
    private ColorFeature colorFeature;

    /** VAT included. */
    @Column(name = "retail_price_pair", precision = 15, scale = 0)
    private BigDecimal retailPricePair;

    @Column(name = "retail_price_piece", precision = 15, scale = 0)
    private BigDecimal retailPricePiece;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LensProductStatus status = LensProductStatus.ACTIVE;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "catalog_import_id")
    private CatalogImport catalogImport;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
