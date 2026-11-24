package vn.ipoms.service.account.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.request.account.CreateRoleRequest;
import vn.ipoms.dto.request.account.UpdateRoleRequest;
import vn.ipoms.dto.response.account.PermissionResponse;
import vn.ipoms.dto.response.account.RoleResponse;
import vn.ipoms.entity.account.Permission;
import vn.ipoms.entity.account.Role;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.PermissionRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRoleRepository;
import vn.ipoms.repository.account.UserRoleRepository.RoleUserCount;
import vn.ipoms.mapper.account.RoleMapper;
import vn.ipoms.service.account.RoleService;
import vn.ipoms.util.DateTimeUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleMapper roleMapper;

    @Override
    public List<RoleResponse> getRoles() {
        Map<Long, Long> assignedUsers = userRoleRepository.countUsersGroupByRole().stream()
                .collect(Collectors.toMap(RoleUserCount::getRoleId, RoleUserCount::getTotal));
        return roleRepository.findAllByDeletedAtIsNullOrderByDefaultRoleDescNameAsc().stream()
                .map(role -> roleMapper.toResponse(role, assignedUsers.getOrDefault(role.getId(), 0L)))
                .toList();
    }

    @Override
    public List<PermissionResponse> getPermissions() {
        return permissionRepository.findAllByOrderByPermissionGroupAscCodeAsc().stream()
                .map(roleMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "Role", reasonArgument = 0, reasonRequired = false)
    public RoleResponse createRole(CreateRoleRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        String name = request.getName().trim();
        ensureUnique(code, name, null);
        Role baseRole = getDefaultBaseRole(request.getBaseRoleId());
        Set<Permission> permissions = validatedPermissions(baseRole, request.getPermissionIds());

        Role role = roleMapper.toEntity(request);
        role.setBaseRole(baseRole);
        role.setCode(code);
        role.setName(name);
        role.setDescription(trimToNull(request.getDescription()));
        role.setPermissions(permissions);
        return roleMapper.toResponse(roleRepository.saveAndFlush(role));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "Role", reasonArgument = 1, reasonRequired = false)
    public RoleResponse updateRole(Long id, UpdateRoleRequest request) {
        Role role = getCustomRole(id);
        checkVersion(role, request.getVersion());
        String name = request.getName().trim();
        ensureUnique(role.getCode(), name, id);
        roleMapper.updateEntity(request, role);
        role.setName(name);
        role.setDescription(trimToNull(request.getDescription()));
        role.setPermissions(validatedPermissions(role.getBaseRole(), request.getPermissionIds()));
        return roleMapper.toResponse(roleRepository.saveAndFlush(role));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.DELETE, entity = "Role", reasonArgument = 2, reasonRequired = false)
    public void deleteRole(Long id, Integer version, String reason) {
        Role role = getCustomRole(id);
        checkVersion(role, version);
        if (userRoleRepository.existsByRoleId(id)) {
            throw new AppException(ErrorCode.ROLE_ASSIGNED);
        }
        role.setActive(false);
        role.setDeletedAt(DateTimeUtils.now());
        roleRepository.saveAndFlush(role);
    }

    private Role getDefaultBaseRole(Long id) {
        Role baseRole = roleRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (!baseRole.isDefaultRole() || !baseRole.isActive()) {
            throw new AppException(ErrorCode.INVALID_ROLE_BASE);
        }
        return baseRole;
    }

    private Role getCustomRole(Long id) {
        Role role = roleRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (role.isDefaultRole()) {
            throw new AppException(ErrorCode.DEFAULT_ROLE_IMMUTABLE);
        }
        return role;
    }

    private Set<Permission> validatedPermissions(Role baseRole, Set<Long> requestedIds) {
        Set<Long> allowedIds = baseRole.getPermissions().stream()
                .map(Permission::getId)
                .collect(Collectors.toSet());
        if (!allowedIds.containsAll(requestedIds)) {
            throw new AppException(ErrorCode.ROLE_PERMISSION_OUTSIDE_BASE);
        }
        List<Permission> permissions = permissionRepository.findAllById(requestedIds);
        if (permissions.size() != requestedIds.size()) {
            throw new AppException(ErrorCode.ROLE_PERMISSION_OUTSIDE_BASE);
        }
        return new LinkedHashSet<>(permissions);
    }

    private void ensureUnique(String code, String name, Long id) {
        boolean duplicateCode = id == null
                ? roleRepository.existsByCodeIgnoreCase(code)
                : roleRepository.existsByCodeIgnoreCaseAndIdNot(code, id);
        if (duplicateCode) {
            throw new DuplicateResourceException("code", code);
        }
        boolean duplicateName = id == null
                ? roleRepository.existsByNameIgnoreCase(name)
                : roleRepository.existsByNameIgnoreCaseAndIdNot(name, id);
        if (duplicateName) {
            throw new DuplicateResourceException("name", name);
        }
    }

    private void checkVersion(Role role, Integer expectedVersion) {
        if (expectedVersion == null || !expectedVersion.equals(role.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
