package vn.ipoms.dto.response.account;

import java.time.LocalDateTime;
import java.util.List;

public record RoleResponse(
        Long id,
        Long baseRoleId,
        String baseRoleName,
        String code,
        String name,
        String description,
        boolean defaultRole,
        boolean active,
        LocalDateTime deletedAt,
        Integer version,
        List<PermissionResponse> permissions,
        /** Accounts holding this role (inactive included); only filled by GET /roles, otherwise null. */
        Long assignedUsers
) {
}
