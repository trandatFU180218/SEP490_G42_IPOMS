package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SetInitialPasswordRequest(
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{43}")
        String token,

        @NotBlank
        @Size(min = 8, max = 72)
        String newPassword) {

    @Override
    public String toString() {
        return "SetInitialPasswordRequest[redacted]";
    }
}
