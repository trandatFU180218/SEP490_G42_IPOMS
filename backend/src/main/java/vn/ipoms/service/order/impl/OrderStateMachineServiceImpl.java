package vn.ipoms.service.order.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.order.OrderStateMachineService;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OrderStateMachineServiceImpl implements OrderStateMachineService {

    private final RxOrderRepository rxOrderRepository;
    private final OrderStatusRepository orderStatusRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final UserRepository userRepository;

    // Transition matrix defining valid status changes (Report-4 Table 2.7 & State Machine)
    private static final Map<OrderStatusCode, Set<OrderStatusCode>> VALID_TRANSITIONS = new EnumMap<>(OrderStatusCode.class);

    static {
        VALID_TRANSITIONS.put(OrderStatusCode.DRAFT, EnumSet.of(
                OrderStatusCode.PENDING,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.PENDING, EnumSet.of(
                OrderStatusCode.RETURNED,
                OrderStatusCode.RECEIVED,
                OrderStatusCode.REJECTED,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.RETURNED, EnumSet.of(
                OrderStatusCode.PENDING,
                OrderStatusCode.READY_FOR_PRODUCTION,
                OrderStatusCode.IN_PROCESS,
                OrderStatusCode.REJECTED,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.RECEIVED, EnumSet.of(
                OrderStatusCode.WAITING_BLANK,
                OrderStatusCode.READY_FOR_PRODUCTION,
                OrderStatusCode.IN_PROCESS,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.WAITING_BLANK, EnumSet.of(
                OrderStatusCode.READY_FOR_PRODUCTION,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.READY_FOR_PRODUCTION, EnumSet.of(
                OrderStatusCode.IN_PROCESS,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.IN_PROCESS, EnumSet.of(
                OrderStatusCode.READY_TO_DELIVERY,
                OrderStatusCode.RETURNED,
                OrderStatusCode.REJECTED,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.READY_TO_DELIVERY, EnumSet.of(
                OrderStatusCode.ON_DELIVERING
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.ON_DELIVERING, EnumSet.of(
                OrderStatusCode.SUCCESS_DELIVERY,
                OrderStatusCode.FAIL_DELIVERY
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.FAIL_DELIVERY, EnumSet.of(
                OrderStatusCode.ON_DELIVERING,
                OrderStatusCode.CANCELLED
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.SUCCESS_DELIVERY, EnumSet.of(
                OrderStatusCode.WARRANTY_IN_PROGRESS
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.WARRANTY_IN_PROGRESS, EnumSet.of(
                OrderStatusCode.SUCCESS_DELIVERY
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.CANCELLED, EnumSet.of(
                OrderStatusCode.RECEIVED,
                OrderStatusCode.WAITING_BLANK,
                OrderStatusCode.READY_FOR_PRODUCTION
        ));
        VALID_TRANSITIONS.put(OrderStatusCode.REJECTED, Collections.emptySet());
    }

    @Override
    @Transactional
    public OrderStatusHistory transition(Long orderId, OrderStatusCode targetStatus, String reason, Long actorUserId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        OrderStatusCode currentStatusCode = OrderStatusCode.valueOf(order.getOrderStatus().getCode());

        if (currentStatusCode == targetStatus) {
            return orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtAsc(orderId).stream()
                    .reduce((first, second) -> second)
                    .orElse(null);
        }

        if (!canTransition(currentStatusCode, targetStatus)) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Invalid order status transition: " + currentStatusCode + " -> " + targetStatus);
        }

        OrderStatus targetStatusEntity = orderStatusRepository.findByCode(targetStatus.name())
                .orElseThrow(ResourceNotFoundException::new);

        OrderStatus fromStatus = order.getOrderStatus();
        order.setOrderStatus(targetStatusEntity);
        rxOrderRepository.save(order);

        User actor = null;
        if (actorUserId != null) {
            actor = userRepository.findById(actorUserId).orElse(null);
        }

        OrderStatusHistory history = OrderStatusHistory.builder()
                .rxOrder(order)
                .fromStatus(fromStatus)
                .toStatus(targetStatusEntity)
                .reason(reason)
                .changedBy(actor)
                .build();

        return orderStatusHistoryRepository.save(history);
    }

    @Override
    public boolean canTransition(OrderStatusCode currentStatus, OrderStatusCode targetStatus) {
        Set<OrderStatusCode> allowed = VALID_TRANSITIONS.get(currentStatus);
        return allowed != null && allowed.contains(targetStatus);
    }

    @Override
    public List<OrderStatusCode> getValidTransitions(OrderStatusCode currentStatus) {
        Set<OrderStatusCode> allowed = VALID_TRANSITIONS.get(currentStatus);
        return allowed != null ? List.copyOf(allowed) : Collections.emptyList();
    }
}
