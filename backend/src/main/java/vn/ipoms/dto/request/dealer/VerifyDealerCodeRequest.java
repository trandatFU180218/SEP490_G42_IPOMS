package vn.ipoms.dto.request.dealer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VerifyDealerCodeRequest {

    /** Official code from the accounting software (GBR-AC-14): digits only, up to 10, unique among dealers. */
    @NotBlank
    @Pattern(regexp = "^\\d{1,10}$")
    private String officialCode;

    @NotNull
    private Integer version;

    /** Optional (UC-AC-14 has no reason field); accepted when sent. */
    @Size(max = 500)
    private String reason;
}
