package vn.ipoms.controller.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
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
import vn.ipoms.service.auth.AuthSession;
import vn.ipoms.util.AppConstants;

import java.time.Duration;

/** Public endpoints: /api/v1/auth/** is permitted in SecurityConfig. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String AUTH_PATH = AppConstants.API_V1 + "/auth";
    private final AuthService authService;

    @Value("${app.auth.refresh-cookie-secure:true}")
    private boolean secureRefreshCookie;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return sessionResponse(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return sessionResponse(authService.refresh(refreshToken));
    }

    @PostMapping("/pin-login")
    public ApiResponse<AuthResponse> loginWithPin(@Valid @RequestBody PinLoginRequest request) {
        return ApiResponse.ok(authService.loginWithPin(request));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return clearRefreshCookie();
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
    public ResponseEntity<ApiResponse<Void>> logout() {
        authService.logout();
        return clearRefreshCookie();
    }

    private ResponseEntity<ApiResponse<AuthResponse>> sessionResponse(AuthSession session) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,
                        refreshCookie(session.refreshToken(), session.refreshTokenMaxAge()).toString())
                .body(ApiResponse.ok(session.authResponse()));
    }

    private ResponseEntity<ApiResponse<Void>> clearRefreshCookie() {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .body(ApiResponse.ok(null));
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(secureRefreshCookie)
                .sameSite("Strict")
                .path(AUTH_PATH)
                .maxAge(maxAge)
                .build();
    }
}
