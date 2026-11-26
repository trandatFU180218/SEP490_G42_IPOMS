package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.ActiveStatus;

@Getter
@Setter
public class SaveEmployeeRequest {
    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9_-]{1,20}$",
            message = "The employee code must contain 1 to 20 letters, digits, underscores or hyphens.")
    private String employeeCode;
    @Size(max = 20)
    private String salesCode;
    @NotBlank @Size(max = 100)
    private String fullName;
    @Pattern(regexp = "^$|^0[0-9]{9}$",
            message = "The phone number must contain 10 digits and start with 0.")
    private String phone;
    @NotBlank @Size(max = 30)
    private String department;
    @Size(max = 50)
    private String position;
    @NotNull
    private ActiveStatus status;
    private Integer version;

    public String getReason() {
        return "Maintain employee " + employeeCode;
    }
}
