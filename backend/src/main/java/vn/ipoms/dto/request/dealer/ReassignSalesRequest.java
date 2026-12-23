package vn.ipoms.dto.request.dealer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReassignSalesRequest {

    @NotNull
    private Long salesEmployeeId;

    @NotBlank
    @Size(max = 255)
    private String reason;

    @NotNull
    private Integer version;

    /**
     * UC-AC-04: id of the Sales assignment that was current when the form opened (null when the dealer had none). The
     * server refuses the change (STALE_DATA, MSG-AC-09) when another reassignment has happened since, even by the same
     * user, because that does not always change the dealer version.
     */
    private Long currentAssignmentId;
}
