package vn.ipoms.dto.request.catalog;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.TintType;

import java.math.BigDecimal;
import java.util.List;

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

    private TintType tintType;

    @JsonIgnore
    private boolean tintTypeProvided;

    private List<@NotNull @Valid ServiceRuleInput> rules;

    @Size(max = 255)
    private String note;

    private Integer version;

    @Size(max = 500)
    private String reason;

    @JsonSetter("tintType")
    public void setTintType(TintType tintType) {
        this.tintType = tintType;
        this.tintTypeProvided = true;
    }

    public record ServiceRuleInput(
            @Positive Long lensTypeId,
            @DecimalMin("1.40")
            @DecimalMax("2.00")
            @Digits(integer = 1, fraction = 2)
            BigDecimal minIndexValue,
            Boolean photochromicAllowed,
            Boolean photochromicRequired
    ) {
    }
}
