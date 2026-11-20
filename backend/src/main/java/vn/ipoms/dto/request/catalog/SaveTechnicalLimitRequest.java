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
public class SaveTechnicalLimitRequest {

    @NotNull
    private Long lensTypeId;

    @NotNull
    private Long refractiveIndexId;

    private Long lensDesignId;

    @NotNull
    private BigDecimal sphMin;

    @NotNull
    private BigDecimal sphMax;

    @NotNull
    private BigDecimal cylMin;

    @NotNull
    private BigDecimal cylMax;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal mcomp;

    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
