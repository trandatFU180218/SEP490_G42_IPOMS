package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lens of the order form, flattened so the client builds its filter dropdowns from the cached
 * list. The type, index and design ids also let it look up the technical limit.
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

    private Long refractiveIndexId;
    private String refractiveIndexName;
    /** Compared with the minimum index of the additional service rules. */
    private BigDecimal refractiveIndexValue;

    private Long coatingId;
    private String coatingName;

    /** Null when the lens has no color feature (photochromic, polarized...). */
    private Long colorFeatureId;
    private String colorFeatureName;

    /** Retail price, VAT included; the server sets the real price when the order is saved. */
    private BigDecimal retailPricePair;

    private BigDecimal retailPricePiece;
}
