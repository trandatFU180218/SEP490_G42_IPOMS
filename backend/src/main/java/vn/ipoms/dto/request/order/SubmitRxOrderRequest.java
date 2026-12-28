package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.util.AppConstants;

import java.util.List;

/**
 * Body of POST /rx-orders/submit: the whole order content plus what the user answered in the
 * over-limit, discount and credit dialogs. The order is saved and submitted in one transaction;
 * the server decides the resulting status. When a 422 asks for a confirmation, the FE shows the
 * dialog and sends the same body again with the answer filled in.
 */
@Getter
@Setter
public class SubmitRxOrderRequest extends SaveRxOrderRequest {

    private List<@NotNull @Positive Long> orderServiceIds;

    /**
     * True once the user has accepted the extra cost of the over-limit service for the eyes
     * above the technical limit (MSG-CM-06).
     */
    private boolean overLimitConfirmed;

    /**
     * Reason for the ORDER_DISCOUNT request, stored in approval_request.reason and
     * rx_order.hold_reason. Required when the discount is above MAX_DISCOUNT_PERCENT (MSG-CM-22).
     */
    @Size(max = 500, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String discountApprovalReason;

    /**
     * True once the user has accepted that the order is held until the Accountant or the
     * Director approves the RELEASE_HELD_ORDER request (MSG-CM-34).
     */
    private boolean creditApprovalConfirmed;
}
