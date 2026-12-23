package vn.ipoms.dto.response.order;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Result of POST /rx-orders/submit and POST /warranty-requests/{id}/warranty-order: the assigned code and
 * what the order is still waiting for. FE shows MSG-CM-11 when no hold is set, MSG-CM-37 otherwise.
 * The confirmations asked before (over limit, discount reason, credit) come as 422 with ErrorResponse.details.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitRxOrderResponse {

    private Long id;
    private String orderCode;




    /** "On Hold - Discount": waiting for the Director (GBR-CM-19, GBR-CM-20). */
    private boolean holdDiscount;

    /** "On Hold - Credit": waiting for the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    private boolean holdCredit;


    /** Message codes to show after submitting, e.g. MSG-CM-29, MSG-CM-33. */
    private List<String> warningCodes;
}
