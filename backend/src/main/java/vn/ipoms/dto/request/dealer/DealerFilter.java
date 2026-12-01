package vn.ipoms.dto.request.dealer;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.DealerStatus;
import java.util.List;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;

/**
 * Query params of GET /dealers. All fields are optional and combined with AND; they only
 * narrow the caller's data scope, they never widen it.
 */
@Getter
@Setter
public class DealerFilter {

    /** Dealer code, name, tax code or phone; partial and case-insensitive. */
    @Size(max = 100)
    private String keyword;

    /** The order form sends ACTIVE; empty means every status. */
    private DealerStatus status;

    /** Any of these statuses (comma separated); Verify Dealer Code sends PENDING_APPROVAL,ACTIVE,INACTIVE (no REJECTED). */
    private List<DealerStatus> statuses;

    private DealerCodeStatus codeStatus;

    private Long salesEmployeeId;

    private CreditStatusResponse.CreditStatus creditStatus;

    private Boolean overdueOnly;

    private Boolean dueSoonOnly;
}
