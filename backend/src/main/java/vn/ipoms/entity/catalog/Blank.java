package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Semi-finished lens blank (phôi). Not linked to other tables yet in the schema.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "blank")
public class Blank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idblank")
    private Long id;

    @Column(name = "blank_code", unique = true)
    private String blankCode;

    @Column(name = "name", length = 100)
    private String name;

    @Column(name = "dia")
    private String dia;

    @Column(name = "base", precision = 5, scale = 2)
    private BigDecimal base;

    /** "add" is a reserved word in MySQL, hence the quoted column name. */
    @Column(name = "`add`", precision = 5, scale = 2)
    private BigDecimal addPower;

    @Column(name = "brand")
    private String brand;

    @Column(name = "design")
    private String design;

    @Column(name = "refractive_index", precision = 5, scale = 3)
    private BigDecimal refractiveIndex;

    @Column(name = "material")
    private String material;

    @Column(name = "color")
    private String color;

    /** Schema column "OVERLAY/COMPLEMENTARY FEATURE" renamed to a valid identifier. */
    @Column(name = "overlay_complementary_feature")
    private String overlayComplementaryFeature;
}
