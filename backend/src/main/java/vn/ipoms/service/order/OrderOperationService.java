package vn.ipoms.service.order;

import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;

public interface OrderOperationService {

    /**
     * CS/Lab reports cannot produce an order or order item (UC-LL-03).
     */
    CannotProduceReport reportCannotProduce(Long orderId, Long orderItemId, Long reasonCategoryId, String explanation, String suggestion, Long actorUserId);

    /**
     * Dealer requests to recall/cancel order before production (UC-CS-02).
     */
    RecallRequest submitRecallRequest(Long orderId, String reason, Long requestedByUserId);

    /** Accepts or declines a pending recall request (UC-CS-02). */
    RecallRequest decideRecallRequest(
            Long recallRequestId,
            boolean approved,
            String note,
            Long decidedByUserId);

    /**
     * CS rejects order with a close reason (UC-CS-12).
     */
    void rejectOrder(Long orderId, String reason, Long actorUserId);

    /** UC-DE-13 step 3.2: Returned → Cancelled with the status history, then CS/Lab is notified. */
    void withdrawOrder(RxOrder order, String reason, Long actorUserId);

    /**
     * Lab Leader sets production stages for an order (UC-LL-01, GBR-LL-10).
     */
    java.util.List<vn.ipoms.entity.production.RxOrderStage> setOrderStages(Long orderId, java.util.List<Long> stageIds, Long userId);

    /**
     * Get stages configured for an order.
     */
    java.util.List<vn.ipoms.entity.production.RxOrderStage> getOrderStages(Long orderId);

    /**
     * Suggest default stages for an order based on coatings (Stages 1, 2, 3, 5 + 4 if AR coat).
     */
    java.util.List<vn.ipoms.entity.production.ProductionStage> getSuggestedStages(Long orderId);
}
