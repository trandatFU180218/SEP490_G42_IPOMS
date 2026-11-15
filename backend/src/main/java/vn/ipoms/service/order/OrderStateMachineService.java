package vn.ipoms.service.order;

import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatusHistory;

import java.util.List;

public interface OrderStateMachineService {

    /**
     * Transition an order to a new target status atomically.
     * Validates transition matrix and creates an OrderStatusHistory record.
     *
     * @param orderId ID of the RxOrder
     * @param targetStatus Target OrderStatusCode
     * @param reason Reason for the transition (e.g. rejection or cannot produce note)
     * @param actorUserId User ID of the actor initiating the change (NULL for system)
     * @return Created OrderStatusHistory record
     */
    OrderStatusHistory transition(Long orderId, OrderStatusCode targetStatus, String reason, Long actorUserId);

    /**
     * Check if a transition from current status to target status is valid.
     */
    boolean canTransition(OrderStatusCode currentStatus, OrderStatusCode targetStatus);

    /**
     * List all valid target statuses reachable from the given current status.
     */
    List<OrderStatusCode> getValidTransitions(OrderStatusCode currentStatus);
}
