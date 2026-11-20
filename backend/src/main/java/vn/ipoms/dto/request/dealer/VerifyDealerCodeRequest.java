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

    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9_-]{2,20}$")
    private String officialCode;

    @NotNull
    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
