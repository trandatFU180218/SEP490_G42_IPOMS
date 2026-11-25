package vn.ipoms.controller.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.request.auth.ChangePasswordRequest;
import vn.ipoms.dto.request.auth.UpdatePersonalProfileRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.dto.response.auth.PersonalProfileResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import vn.ipoms.service.auth.AuthService;
import vn.ipoms.util.AppConstants;

/** Public endpoints: /api/v1/auth/** is permitted in SecurityConfig. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/pin-login")
    public ApiResponse<AuthResponse> loginWithPin(@Valid @RequestBody PinLoginRequest request) {
        return ApiResponse.ok(authService.loginWithPin(request));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PersonalProfileResponse> getPersonalProfile() {
        return ApiResponse.ok(authService.getPersonalProfile());
    }

    @PatchMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PersonalProfileResponse> updatePersonalProfile(
            @Valid @RequestBody UpdatePersonalProfileRequest request) {
        return ApiResponse.ok(authService.updatePersonalProfile(request));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> logout() {
        authService.logout();
        return ApiResponse.ok(null);
    }
}
