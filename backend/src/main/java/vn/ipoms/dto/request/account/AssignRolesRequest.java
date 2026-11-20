package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class AssignRolesRequest {

    @NotEmpty
    private Set<Long> roleIds = new HashSet<>();

    @NotNull
    private Integer version;

    @NotBlank
    @Size(max = 500)
    private String reason;
}
