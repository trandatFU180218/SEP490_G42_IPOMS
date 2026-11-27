package vn.ipoms.service.auth;

import java.time.Duration;
import vn.ipoms.dto.response.auth.AuthResponse;

public record AuthSession(
        AuthResponse authResponse,
        String refreshToken,
        Duration refreshTokenMaxAge) {

    @Override
    public String toString() {
        return "AuthSession[credentials=redacted]";
    }
}
