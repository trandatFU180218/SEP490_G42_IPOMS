package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /rx-orders/{id}/submit. The server decides the resulting status; these fields
 * only carry what the user answered in the discount and credit dialogs.
 */
@Getter
@Setter
public class SubmitRxOrderRequest {

    /**
     * Reason for a DISCOUNT_APPROVAL request, stored in request.description. Required when the
     * discount is above 65% (GBR-19).
     */
    @Size(max = 255)
    private String discountApprovalReason;

    /**
     * True once the user has accepted that the order waits for a CREDIT_APPROVAL request
     * (MSG34).
     */
    private boolean creditApprovalConfirmed;
}
