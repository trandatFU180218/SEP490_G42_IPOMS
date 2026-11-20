package vn.ipoms.service.account;

import vn.ipoms.dto.request.account.CreateRoleRequest;
import vn.ipoms.dto.request.account.UpdateRoleRequest;
import vn.ipoms.dto.response.account.PermissionResponse;
import vn.ipoms.dto.response.account.RoleResponse;

import java.util.List;

public interface RoleService {

    List<RoleResponse> getRoles();

    List<PermissionResponse> getPermissions();

    RoleResponse createRole(CreateRoleRequest request);

    RoleResponse updateRole(Long id, UpdateRoleRequest request);

    void deleteRole(Long id, Integer version, String reason);
}
