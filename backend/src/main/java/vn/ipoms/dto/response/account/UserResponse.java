package vn.ipoms.dto.response.account;

import vn.ipoms.entity.enums.UserAccountStatus;

import java.util.List;

public record UserResponse(
        Long id,
        String username,
        String email,
        String phone,
        UserAccountStatus status,
        boolean mustChangePassword,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String employeeDepartment,
        Integer version,
        List<RoleResponse> roles
) {
}
