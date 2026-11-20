package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountActionRequest {

    @NotNull
    private Integer version;

    @Size(max = 500)
    private String reason;

    public String getReason() {
        return reason == null || reason.isBlank() ? "Confirmed administrative account action" : reason;
    }
}
