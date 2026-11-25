package vn.ipoms.controller.account;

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

@RestController
@RequestMapping(AppConstants.API_V1 + "/users")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ACCOUNT_MANAGE')")
public class UserAccountController {

    private final UserAccountService userAccountService;

    @GetMapping
    public ApiResponse<PageResponse<UserResponse>> getUsers(
            @Valid UserFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "username",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(userAccountService.getUsers(filter, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
        return ApiResponse.ok(userAccountService.getUser(id));
    }

    @PostMapping
    public ApiResponse<vn.ipoms.dto.response.account.CreatedUserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok(userAccountService.createUser(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserResponse> updateUser(@PathVariable Long id,
                                                 @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok(userAccountService.updateUser(id, request));
    }

    @PutMapping("/{id}/roles")
    public ApiResponse<UserResponse> assignRoles(@PathVariable Long id,
                                                  @Valid @RequestBody AssignRolesRequest request) {
        return ApiResponse.ok(userAccountService.assignRoles(id, request));
    }

    @PostMapping("/{id}/activate")
    public ApiResponse<UserResponse> activate(@PathVariable Long id,
                                               @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.activate(id, request));
    }

    @PostMapping("/{id}/deactivate")
    public ApiResponse<UserResponse> deactivate(@PathVariable Long id,
                                                 @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.deactivate(id, request));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<ResetPasswordResponse> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.resetPassword(id, request));
    }

    @PostMapping("/{id}/reset-pin")
    public ApiResponse<vn.ipoms.dto.response.account.ResetPinResponse> resetPin(@PathVariable Long id,
                                      @Valid @RequestBody AccountActionRequest request) {
        return ApiResponse.ok(userAccountService.resetPin(id, request));
    }
}
