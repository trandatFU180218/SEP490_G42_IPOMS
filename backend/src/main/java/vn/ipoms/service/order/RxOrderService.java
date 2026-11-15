package vn.ipoms.service.order;

import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;

/** RX order use cases (UC-DE-01). */
public interface RxOrderService {

    /**
     * Saves and submits a new order in one transaction: prices and the technical limit
     * (calculateTotal), the discount check, the credit check, then the order code. The order is
     * always PENDING; holdDiscount / holdCredit tell whether it still waits for an approval
     * (GBR-CM-20). Nothing is saved when a confirmation is still required (422).
     */
    SubmitRxOrderResponse submit(SubmitRxOrderRequest request);
}
