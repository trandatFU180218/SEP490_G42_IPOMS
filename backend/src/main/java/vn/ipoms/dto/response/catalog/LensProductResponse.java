package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lens of the order form, flattened so the client builds its filter dropdowns from the cached
 * list. The id is sent back to load the additional services that fit this lens.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LensProductResponse {

    private Long id;

    private String daisyCode;

    private String nameDaisy;

    private Long brandId;
    private String brandName;

    private Long lensTypeId;
    private String lensTypeName;

    private Long lensDesignId;
    private String lensDesignName;

    private Long visionZoneId;
    private String visionZoneName;

    private Long refractiveIndexId;
    private String refractiveIndexName;

    private Long lensMaterialId;
    private String lensMaterialName;

    private Long coatingId;
    private String coatingName;

    /** Null when the lens has no color. */
    private Long lensColorId;
    private String lensColorName;

    /** Null when the lens has no color feature (photochromic, polarized...). */
    private Long colorFeatureId;
    private String colorFeatureName;

    /** Retail price, VAT included; the server sets the real price when the order is saved. */
    private BigDecimal retailPricePair;

    private BigDecimal retailPricePiece;
}
