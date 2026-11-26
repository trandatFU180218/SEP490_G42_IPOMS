package vn.ipoms.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdatePersonalProfileRequest(
        @NotBlank
        @Pattern(regexp = "^0[0-9]{9}$",
                message = "The phone number must contain 10 digits and start with 0.")
        String phone,

        @NotNull
        Integer version) {
}
