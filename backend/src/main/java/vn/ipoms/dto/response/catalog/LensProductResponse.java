package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.LensProductStatus;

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

    private String lwCode;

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

    private LensProductStatus status;

    /** Non-null when the backend hides a product because no applicable price exists. */
    private String unavailabilityReason;

    private Integer version;

    private String availability;

    private List<String> unavailableReasons;

    private String priceListVersion;

    private Long blankCount;
}
