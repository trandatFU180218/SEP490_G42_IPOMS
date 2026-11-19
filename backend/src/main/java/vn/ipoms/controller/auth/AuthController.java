package vn.ipoms.controller.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.request.auth.SetInitialPasswordRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.service.account.AccountSetupService;
import vn.ipoms.service.auth.AuthService;
import vn.ipoms.util.AppConstants;

/** Public endpoints: /api/v1/auth/** is permitted in SecurityConfig. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AccountSetupService accountSetupService;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/pin-login")
    public ApiResponse<AuthResponse> loginWithPin(@Valid @RequestBody PinLoginRequest request) {
        return ApiResponse.ok(authService.loginWithPin(request));
    }

    @PostMapping("/setup-password")
    public ApiResponse<Void> setInitialPassword(
            @Valid @RequestBody SetInitialPasswordRequest request) {
        accountSetupService.setInitialPassword(request.token(), request.newPassword());
        return ApiResponse.ok(null);
    }
}
