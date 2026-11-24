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

    /** Optional: UC-SA-04/05 have no reason step; the audit revision keeps actor, time and before/after values. */
    @Size(max = 500)
    private String reason;
}
