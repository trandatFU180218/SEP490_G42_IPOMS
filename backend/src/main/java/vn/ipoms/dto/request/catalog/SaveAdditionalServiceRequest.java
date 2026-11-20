package vn.ipoms.dto.request.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.PriceUnit;

import java.math.BigDecimal;

@Getter
@Setter
public class SaveAdditionalServiceRequest {

    @NotBlank
    @Pattern(regexp = "^[0-9]{6}$")
    private String serviceCode;

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotNull
    private Long serviceGroupId;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    private BigDecimal retailPrice;

    @NotNull
    private PriceUnit priceUnit;

    private boolean mandatoryOverLimit;

    private boolean mirrorCoating;

    @Size(max = 255)
    private String note;

    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
