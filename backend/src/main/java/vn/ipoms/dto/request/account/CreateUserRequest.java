package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class CreateUserRequest {

    @NotNull
    private Long employeeId;

    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$")
    private String username;

    @NotBlank
    @Email
    @Size(max = 100)
    private String email;

    @Pattern(regexp = "^[0-9+() .-]{0,15}$")
    private String phone;

    @NotEmpty
    private Set<Long> roleIds = new HashSet<>();

    @Size(max = 500)
    private String reason;

    public String getReason() {
        return reason == null || reason.isBlank() ? "Created internal account" : reason;
    }
}
