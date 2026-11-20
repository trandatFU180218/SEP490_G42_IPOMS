package vn.ipoms.dto.request.dealer;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateCreditTermsRequest {

    @NotNull
    @Digits(integer = 15, fraction = 0)
    private BigDecimal creditLimit;

    @Min(1)
    @Max(365)
    private Integer paymentTermDays;

    /** Omit to keep the existing note, or send an empty string to clear it. */
    @Size(max = 500)
    private String debtNote;

    @NotBlank
    @Size(max = 500)
    private String reason;

    @NotNull
    private Integer version;
}
