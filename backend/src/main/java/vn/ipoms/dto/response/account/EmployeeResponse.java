package vn.ipoms.dto.response.account;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.UserAccountStatus;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeResponse {

    private Long id;
    private String employeeCode;
    private String salesCode;
    private String fullName;
    private String phone;
    private String department;
    private String position;
    private String status;
    private Integer version;
    private LinkedUser linkedUser;

    public record LinkedUser(Long id, String username, UserAccountStatus status) {}

    public static EmployeeResponse from(Employee emp) {
        if (emp == null) return null;
        return EmployeeResponse.builder()
                .id(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .salesCode(emp.getSalesCode())
                .fullName(emp.getFullName())
                .phone(emp.getPhone())
                .department(emp.getDepartment())
                .position(emp.getPosition())
                .status(emp.getStatus() != null ? emp.getStatus().name() : null)
                .version(emp.getVersion())
                .build();
    }
}
