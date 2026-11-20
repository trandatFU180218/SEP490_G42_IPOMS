package vn.ipoms.mapper.account;

import java.util.Comparator;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import vn.ipoms.dto.request.account.CreateRoleRequest;
import vn.ipoms.dto.request.account.UpdateRoleRequest;
import vn.ipoms.dto.response.account.PermissionResponse;
import vn.ipoms.dto.response.account.RoleResponse;
import vn.ipoms.entity.account.Permission;
import vn.ipoms.entity.account.Role;
import vn.ipoms.mapper.MapStructConfig;

@Mapper(config = MapStructConfig.class, uses = PermissionMapper.class)
public interface RoleMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "baseRole", ignore = true)
    @Mapping(target = "code", ignore = true)
    @Mapping(target = "defaultRole", constant = "false")
    @Mapping(target = "active", constant = "true")
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "permissions", ignore = true)
    Role toEntity(CreateRoleRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "baseRole", ignore = true)
    @Mapping(target = "code", ignore = true)
    @Mapping(target = "defaultRole", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "permissions", ignore = true)
    void updateEntity(UpdateRoleRequest request, @MappingTarget Role role);

    @Mapping(target = "baseRoleId", source = "baseRole.id")
    @Mapping(target = "baseRoleName", source = "baseRole.name")
    @Mapping(target = "permissions", expression = "java(sortedPermissions(role))")
    RoleResponse toResponse(Role role);

    PermissionResponse toResponse(Permission permission);

    default List<PermissionResponse> sortedPermissions(Role role) {
        return role.getPermissions().stream()
                .sorted(Comparator.comparing(Permission::getPermissionGroup)
                        .thenComparing(Permission::getCode))
                .map(this::toResponse)
                .toList();
    }
}
