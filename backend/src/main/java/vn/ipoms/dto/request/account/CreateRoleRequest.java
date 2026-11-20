package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class CreateRoleRequest {

    @NotNull
    private Long baseRoleId;

    @NotBlank
    @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,29}$")
    private String code;

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 255)
    private String description;

    @NotNull
    private Set<Long> permissionIds = new HashSet<>();

    @NotBlank
    @Size(max = 500)
    private String reason;
}
