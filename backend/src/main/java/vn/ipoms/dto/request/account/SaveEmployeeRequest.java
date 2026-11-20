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
    @NotBlank @Size(max = 20)
    private String employeeCode;
    @Size(max = 20)
    private String salesCode;
    @NotBlank @Size(max = 100)
    private String fullName;
    @Pattern(regexp = "^$|^[0-9+ -]{8,15}$")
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
