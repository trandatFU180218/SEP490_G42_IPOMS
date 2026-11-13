package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A blank a finished lens can be made from, per import version (GBR-SA-01).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lens_blank_conversion",
        uniqueConstraints = @UniqueConstraint(name = "uq_lens_blank_conversion",
                columnNames = {"catalog_import_id", "lens_product_id", "blank_id"}),
        indexes = {
                @Index(name = "idx_lbc_lens", columnList = "lens_product_id"),
                @Index(name = "idx_lbc_blank", columnList = "blank_id")
        })
public class LensBlankConversion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_import_id", nullable = false)
    private CatalogImport catalogImport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_product_id", nullable = false)
    private LensProduct lensProduct;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blank_id", nullable = false)
    private Blank blank;
}
