package vn.ipoms.controller.account;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.AccountActionRequest;
import vn.ipoms.dto.request.account.AssignRolesRequest;
import vn.ipoms.dto.request.account.CreateUserRequest;
import vn.ipoms.dto.request.account.UpdateUserRequest;
import vn.ipoms.dto.request.account.UserFilter;
import vn.ipoms.dto.response.account.ResetPasswordResponse;
import vn.ipoms.dto.response.account.UserResponse;
import vn.ipoms.service.account.UserAccountService;
import vn.ipoms.util.AppConstants;

@Tag(name = "User Accounts", description = "User account administration")
@RestController
@RequestMapping(AppConstants.API_V1 + "/users")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ACCOUNT_MANAGE')")
public class UserAccountController {

    private final UserAccountService userAccountService;

    @Operation(summary = "List user accounts (paged, filterable)")
    @GetMapping
    public ApiResponse<PageResponse<UserResponse>> getUsers(
            @Valid UserFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "username",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(userAccountService.getUsers(filter, pageable));
    }

    @Operation(summary = "Get user account by ID")
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
        return ApiResponse.ok(userAccountService.getUser(id));
    }

    @Operation(summary = "Create a user account")
    @PostMapping
    public ApiResponse<vn.ipoms.dto.response.account.CreatedUserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(userAccountService.createUser(request));
    }

    @Operation(summary = "Update a user account")
    @PutMapping("/{id}")
    public ApiResponse<UserResponse> updateUser(@PathVariable Long id,
                                                 @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok(userAccountService.updateUser(id, request));
    }

    @Operation(summary = "Assign roles to a user account")
    @PutMapping("/{id}/roles")
    public ApiResponse<UserResponse> assignRoles(@PathVariable Long id,
                                                  @Valid @RequestBody AssignRolesRequest request) {
        return ApiResponse.ok(userAccountService.assignRoles(id, request));
    }

    @Operation(summary = "Activate a user account")
    @PostMapping("/{id}/activate")
    public ApiResponse<UserResponse> activate(@PathVariable Long id,
                                               @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.activate(id, request));
    }

    @Operation(summary = "Deactivate a user account")
    @PostMapping("/{id}/deactivate")
    public ApiResponse<UserResponse> deactivate(@PathVariable Long id,
                                                 @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.deactivate(id, request));
    }

    @Operation(summary = "Reset a user's password")
    @PostMapping("/{id}/reset-password")
    public ApiResponse<ResetPasswordResponse> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.resetPassword(id, request));
    }

    @Operation(summary = "Reset a user's PIN")
    @PostMapping("/{id}/reset-pin")
    public ApiResponse<vn.ipoms.dto.response.account.ResetPinResponse> resetPin(@PathVariable Long id,
                                      @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.resetPin(id, request));
    }
}
