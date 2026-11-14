package vn.ipoms.entity.catalog;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.BlankType;

import java.math.BigDecimal;

/**
 * Semi-finished blank of one import version (FILE-05, UC-SA-14).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "blank",
        uniqueConstraints = @UniqueConstraint(name = "uq_blank_version_code",
                columnNames = {"catalog_import_id", "blank_code"}),
        indexes = @Index(name = "idx_blank_code", columnList = "blank_code"))
public class Blank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_import_id", nullable = false)
    private CatalogImport catalogImport;

    @Column(name = "blank_code", nullable = false, length = 30)
    private String blankCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "refractive_index_id", nullable = false)
    private RefractiveIndex refractiveIndex;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_material_id", nullable = false)
    private LensMaterial lensMaterial;

    @Column(name = "base", precision = 4, scale = 2)
    private BigDecimal base;

    @Column(name = "dia")
    private Integer dia;

    @Column(name = "add_power", precision = 4, scale = 2)
    private BigDecimal addPower;

    @Enumerated(EnumType.STRING)
    @Column(name = "blank_type", nullable = false, length = 10)
    private BlankType blankType;
}
