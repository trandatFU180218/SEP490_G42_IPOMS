package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.ActiveStatus;

@Getter
@Setter
public class EmployeeFilter {
    @Size(max = 100)
    private String keyword;
    @Size(max = 30)
    private String department;
    @Size(max = 50)
    private String position;
    private ActiveStatus status;
    private String role;
}
