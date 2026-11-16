package vn.ipoms.dto.response.order;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One lens line of an order. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {

    private Long id;

    private Long lensId;

    /** Lens.nameDaisy, the name shown to dealers. */
    private String lensName;

    /** Lens product attributes shown on the order detail (UC-DE-02). */
    private String brandName;
    private String lensTypeName;
    private String lensDesignName;
    private String refractiveIndexName;
    private String materialName;
    private String colorName;
    /** Photochromic / Polar X. */
    private String colorFeatureName;

    /** Retail amount of the whole line: pairs at the pair price, the rest at the single price. */
    private BigDecimal unitPrice;
    private BigDecimal lineTotal;
    private String pairType;
    private Integer quantity;

    private String jobNo;
    private Long jobId;
    private String jobStatus;
    private String coatingName;
    private Boolean hasArCoat;
    private String mirrorColor;

    private List<OrderEyeResponse> eyes;

    /** Additional services of this line, retail price frozen on the order. */
    private List<OrderAdditionalServiceResponse> services;
}
