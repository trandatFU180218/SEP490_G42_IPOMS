package vn.ipoms.dto.response.auth;

import java.util.List;

public record PersonalProfileResponse(
        String fullName,
        String username,
        String email,
        String phone,
        List<String> roles,
        String employeeCode,
        String department,
        String organizationName,
        String organizationCode,
        String organizationAddress,
        Integer version) {
}
