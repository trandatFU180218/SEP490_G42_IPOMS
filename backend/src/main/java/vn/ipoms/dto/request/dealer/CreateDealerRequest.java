package vn.ipoms.dto.request.dealer;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateDealerRequest {

    @NotBlank
    @Size(max = 150)
    private String dealerName;

    @NotBlank
    @Pattern(regexp = "^(?:[0-9]{10}|[0-9]{13})$")
    private String taxCode;

    @NotBlank
    @Size(max = 255)
    private String address;

    @NotBlank
    @Size(max = 100)
    private String contactPerson;

    @NotBlank
    @Pattern(regexp = "^0[0-9]{9}$")
    private String phone;

    @NotBlank
    @Email
    @Size(max = 100)
    private String email;

    @NotNull
    @DecimalMin("0")
    @DecimalMax("100")
    @Digits(integer = 3, fraction = 2)
    private BigDecimal discountPercent;

    @Size(max = 255)
    private String discountNote;

    @Size(max = 255)
    private String overMaxReason;

    private boolean confirmSimilar;
}
