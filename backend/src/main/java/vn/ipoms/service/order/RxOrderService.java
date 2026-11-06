package vn.ipoms.service.order;

import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.RxOrderResponse;

public interface RxOrderService {

    /** Saves a new order as Draft, without an order code (GBR-18). */
    RxOrderResponse createDraft(SaveRxOrderRequest request);

    /** Replaces the content of a draft; only its creator may do this (GBR-18). */
    RxOrderResponse updateDraft(Long orderId, SaveRxOrderRequest request);

    /** Validates the whole order, checks credit, assigns the code and sets the next status. */
    RxOrderResponse submit(Long orderId, SubmitRxOrderRequest request);
}
