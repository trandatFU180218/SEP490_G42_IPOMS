package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdatePersonalProfileRequest(
        @NotBlank
        @Pattern(regexp = "^(?=.*[0-9])[0-9+() .-]{1,15}$")
        String phone,

        @NotNull
        Integer version) {
}
