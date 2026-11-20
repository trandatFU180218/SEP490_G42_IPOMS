package vn.ipoms.dto.request.approval;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RejectRequest {
    @NotBlank
    @Size(max = 500)
    private String reason;
    @NotNull
    private Integer version;
}
