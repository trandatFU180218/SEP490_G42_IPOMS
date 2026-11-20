package vn.ipoms.dto.request.dealer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateBranchRequest {

    @NotNull
    @Positive
    private Long dealerId;

    @NotBlank
    @Size(max = 150)
    private String branchName;

    @NotBlank
    @Size(max = 255)
    private String deliveryAddress;

    @NotBlank
    @Size(max = 100)
    private String receiverName;

    @NotBlank
    @Pattern(regexp = "^0[0-9]{9}$")
    private String phone;

    @NotBlank
    @Email
    @Size(max = 100)
    private String email;
}
