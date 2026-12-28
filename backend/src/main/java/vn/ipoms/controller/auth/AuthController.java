package vn.ipoms.controller.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Authentication", description = "Sign in, session refresh, sign out and the current user's own profile")
@RestController
@RequestMapping(AppConstants.API_V1 + "/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String AUTH_PATH = AppConstants.API_V1 + "/auth";
    private final AuthService authService;

    @Value("${app.auth.refresh-cookie-secure:true}")
    private boolean secureRefreshCookie;

    @Operation(summary = "Log in with username and password",
            description = "Returns the access token and sets the HttpOnly `refresh_token` cookie.")
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return sessionResponse(authService.login(request));
    }

    @Operation(summary = "Refresh the session",
            description = "Issues a new access token from the `refresh_token` cookie and sets a new cookie. Takes no body.")
    @SecurityRequirements
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return sessionResponse(authService.refresh(refreshToken));
    }

    @Operation(summary = "Log in with a PIN",
            description = "Returns an access token. Does not set a refresh cookie.")
    @SecurityRequirements
    @PostMapping("/pin-login")
    public ApiResponse<AuthResponse> loginWithPin(@Valid @RequestBody PinLoginRequest request) {
        return ApiResponse.ok(authService.loginWithPin(request));
    }

    @Operation(summary = "Change own password",
            description = "Clears the `refresh_token` cookie on success.")
    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return clearRefreshCookie();
    }

    @Operation(summary = "Get own profile")
    @GetMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PersonalProfileResponse> getPersonalProfile() {
        return ApiResponse.ok(authService.getPersonalProfile());
    }

    @Operation(summary = "Update own profile")
    @PatchMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PersonalProfileResponse> updatePersonalProfile(
            @Valid @RequestBody UpdatePersonalProfileRequest request) {
        return ApiResponse.ok(authService.updatePersonalProfile(request));
    }

    @Operation(summary = "Log out",
            description = "Ends the current session and clears the `refresh_token` cookie.")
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
