package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /auth/login. login is either the user name or the email; a value containing
 * "@" is looked up as an email.
 */
@Getter
@Setter
public class LoginRequest {

    @NotBlank(message = "Please enter your user name or email.")
    @Size(max = 100)
    private String login;

    @NotBlank(message = "Please enter your password.")
    @Size(max = 100)
    private String password;
}
