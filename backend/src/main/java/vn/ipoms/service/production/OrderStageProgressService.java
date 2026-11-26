package vn.ipoms.service.production;

import vn.ipoms.dto.response.order.OrderStageResponse;

import java.util.List;

/** Stage progress of one order for the Lab Leader order detail (UC-LL-02, View Stage Progress). */
public interface OrderStageProgressService {

    /**
     * The order's stages (rx_order_stage, set at release) in stage order, each with its active JOBs and their latest
     * execution of that stage. Empty before release.
     */
    List<OrderStageResponse> getStageProgress(Long orderId);
}
