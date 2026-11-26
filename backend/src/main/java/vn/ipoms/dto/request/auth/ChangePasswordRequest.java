package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank @Size(max = 72) String currentPassword,
        @NotBlank
        @Size(min = 8, max = 64)
        @Pattern(
                regexp = "(?s)^(?=.*[A-Za-z])(?=.*[0-9]).*$",
                message = "The new password must contain at least one letter and one digit.")
        String newPassword) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[passwords=redacted]";
    }
}
