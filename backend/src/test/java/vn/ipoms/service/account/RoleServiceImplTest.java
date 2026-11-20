package vn.ipoms.service.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.request.account.CreateRoleRequest;
import vn.ipoms.entity.account.Permission;
import vn.ipoms.entity.account.Role;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.PermissionRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRoleRepository;
import vn.ipoms.service.account.impl.RoleServiceImpl;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock private RoleRepository roleRepository;
    @Mock private PermissionRepository permissionRepository;
    @Mock private UserRoleRepository userRoleRepository;

    @InjectMocks private RoleServiceImpl service;

    @Test
    void createRoleRejectsPermissionOutsideBaseRoleCeiling() {
        Permission allowed = Permission.builder().id(1L).code("ACCOUNT_MANAGE")
                .name("Manage account").permissionGroup("ACCOUNT").build();
        Role base = Role.builder().id(10L).code("ADMIN").name("System Admin")
                .defaultRole(true).active(true).permissions(new LinkedHashSet<>(Set.of(allowed))).build();
        CreateRoleRequest request = new CreateRoleRequest();
        request.setBaseRoleId(10L);
        request.setCode("CATALOG_ADMIN");
        request.setName("Catalog Admin");
        request.setPermissionIds(Set.of(999L));
        request.setReason("Create a least-privilege catalog role");

        when(roleRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(base));

        assertThatThrownBy(() -> service.createRole(request))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ROLE_PERMISSION_OUTSIDE_BASE);
    }
}
