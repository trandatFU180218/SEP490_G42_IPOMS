package vn.ipoms.dto.request.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class SaveLensProductRequest {

    @NotBlank
    @Size(max = 30)
    private String daisyCode;

    @NotBlank
    @Size(max = 150)
    private String nameDaisy;

    @Size(max = 20)
    private String lwCode;

    @NotNull private Long brandId;
    @NotNull private Long lensTypeId;
    @NotNull private Long lensDesignId;
    @NotNull private Long visionZoneId;
    @NotNull private Long refractiveIndexId;
    @NotNull private Long lensMaterialId;
    @NotNull private Long coatingId;
    private Long lensColorId;
    private Long colorFeatureId;

    /** Admin lifecycle state; null keeps backward compatibility with the order-form catalog API. */
    private vn.ipoms.entity.enums.LensProductStatus status;

    @DecimalMin(value = "1")
    private BigDecimal retailPricePair;

    @DecimalMin(value = "1")
    private BigDecimal retailPricePiece;

    /** Null on create; mandatory on update for optimistic locking. */
    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
