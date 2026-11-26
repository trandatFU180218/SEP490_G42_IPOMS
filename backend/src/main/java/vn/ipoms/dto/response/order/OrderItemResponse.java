package vn.ipoms.dto.response.order;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.FrameType;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.TintType;

/** One lens line of an order. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {

    private Long id;

    private Long lensId;

    private String daisyCode;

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
    private String stageName;
    private StageExecutionStatus stageStatus;
    private String coatingName;
    private Boolean hasArCoat;

    /** LensWare code of the lens product (lens_product.lw_code). */
    private String lwCode;

    /** Progressive corridor length, mm. */
    private Integer corridorMm;

    private TintType tintType;
    private String tintColor;
    /** Tint density, %. */
    private Integer tintDensity;

    /** Mirror coating colour. */
    private String mirrorColor;

    /** Frame and fitting data. */
    private FrameType frameType;
    private String frameShape;
    private BigDecimal frameA;
    private BigDecimal frameB;
    private BigDecimal frameC;
    private BigDecimal frameD;
    private BigDecimal bvd;
    private BigDecimal pantoscopicTilt;
    /** Named explicitly: Jackson would otherwise write Lombok's getZTilt() as "ztilt". */
    @JsonProperty("zTilt")
    private BigDecimal zTilt;

    /** Note of this line. */
    private String note;

    private List<OrderEyeResponse> eyes;

    /** Additional services of this line, retail price frozen on the order. */
    private List<OrderAdditionalServiceResponse> services;
}
