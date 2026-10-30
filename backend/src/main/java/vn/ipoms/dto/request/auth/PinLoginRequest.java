package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /auth/pin-login, used on production / QC stations. The employee must have a
 * linked login account (user.employee_id).
 */
@Getter
@Setter
public class PinLoginRequest {

    @NotBlank(message = "Please enter your employee code.")
    @Size(max = 45)
    private String employeeCode;

    @NotBlank(message = "Please enter your PIN.")
    @Pattern(regexp = "\\d{4,6}", message = "PIN must be 4 to 6 digits.")
    private String pin;
}
