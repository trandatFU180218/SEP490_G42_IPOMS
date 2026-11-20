package vn.ipoms.controller.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.account.CreateRoleRequest;
import vn.ipoms.dto.request.account.UpdateRoleRequest;
import vn.ipoms.dto.response.account.RoleResponse;
import vn.ipoms.service.account.RoleService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1 + "/roles")
@RequiredArgsConstructor
@Validated
@PreAuthorize("hasAuthority('ROLE_MANAGE')")
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    public ApiResponse<List<RoleResponse>> getRoles() {
        return ApiResponse.ok(roleService.getRoles());
    }

    @PostMapping
    public ApiResponse<RoleResponse> createRole(@Valid @RequestBody CreateRoleRequest request) {
        return ApiResponse.ok(roleService.createRole(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<RoleResponse> updateRole(@PathVariable Long id,
                                                 @Valid @RequestBody UpdateRoleRequest request) {
        return ApiResponse.ok(roleService.updateRole(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteRole(@PathVariable Long id,
                                        @RequestParam @NotNull Integer version,
                                        @RequestParam @NotBlank @Size(max = 500) String reason) {
        roleService.deleteRole(id, version, reason);
        return ApiResponse.message("Role deactivated successfully.");
    }
}
