package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateUserRequest {

    @NotBlank
    @Email
    @Size(max = 100)
    private String email;

    @Pattern(regexp = "^[0-9+() .-]{0,15}$")
    private String phone;

    @NotNull
    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
