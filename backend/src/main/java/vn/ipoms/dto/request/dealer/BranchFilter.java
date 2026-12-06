package vn.ipoms.dto.request.dealer;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.ActiveStatus;

@Getter
@Setter
public class BranchFilter {

    /** Partial, case-insensitive match on the branch code or name. */
    @Size(max = 100)
    private String keyword;

    private ActiveStatus status;

    /** Required for Sales, Accountant and Director. Head-office scope comes from the signed-in account. */
    @Positive
    private Long dealerId;
}
