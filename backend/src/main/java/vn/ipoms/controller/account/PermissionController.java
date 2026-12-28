package vn.ipoms.controller.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.account.PermissionResponse;
import vn.ipoms.service.account.RoleService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@Tag(name = "Permissions", description = "Permission catalog used when editing roles")
@RestController
@RequestMapping(AppConstants.API_V1 + "/permissions")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_MANAGE')")
public class PermissionController {

    private final RoleService roleService;

    @Operation(summary = "List all permissions")
    @GetMapping
    public ApiResponse<List<PermissionResponse>> getPermissions() {
        return ApiResponse.ok(roleService.getPermissions());
    }
}
