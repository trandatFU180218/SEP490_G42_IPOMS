package vn.ipoms.service.order.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.RxOrderStageId;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderStateMachineService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderOperationServiceImpl implements OrderOperationService {

    private final RxOrderRepository rxOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ReasonCategoryRepository reasonCategoryRepository;
    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final UserRepository userRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final RxOrderStageRepository rxOrderStageRepository;
    private final ProductionStageRepository productionStageRepository;

    @Override
    @Transactional
    public CannotProduceReport reportCannotProduce(Long orderId, Long orderItemId, Long reasonCategoryId, String explanation, String suggestion, Long actorUserId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        String currentCode = order.getOrderStatus() != null ? order.getOrderStatus().getCode() : null;
        boolean inReviewStatus = "RECEIVED".equalsIgnoreCase(currentCode) || "WAITING_BLANK".equalsIgnoreCase(currentCode);
        if (!inReviewStatus || order.isHoldCredit() || order.isHoldDiscount()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        List<CannotProduceReport> existingReports = cannotProduceReportRepository.findByRxOrderId(orderId);
        if (existingReports != null && !existingReports.isEmpty()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        if (explanation == null || explanation.trim().length() < 20) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Explanation must be at least 20 characters");
        }

        OrderItem orderItem = null;
        if (orderItemId != null) {
            orderItem = orderItemRepository.findById(orderItemId)
                    .orElseThrow(ResourceNotFoundException::new);
        }

        ReasonCategory reasonCategory = reasonCategoryRepository.findById(reasonCategoryId)
                .orElseThrow(ResourceNotFoundException::new);

        CannotProduceReport report = CannotProduceReport.builder()
                .rxOrder(order)
                .orderItem(orderItem)
                .reasonCategory(reasonCategory)
                .explanation(explanation.trim())
                .suggestion(suggestion)
                .createdBy(actorUserId != null ? actorUserId : 1L)
                .build();

        return cannotProduceReportRepository.save(report);
    }

    @Override
    @Transactional
    public RecallRequest submitRecallRequest(Long orderId, String reason, Long requestedByUserId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        User requestedBy = userRepository.findById(requestedByUserId)
                .orElseThrow(ResourceNotFoundException::new);

        RecallRequest request = RecallRequest.builder()
                .rxOrder(order)
                .reason(reason)
                .status(RecallRequestStatus.PENDING)
                .requestedBy(requestedBy)
                .build();

        return recallRequestRepository.save(request);
    }

    @Override
    @Transactional
    public RecallRequest decideRecallRequest(Long recallRequestId, boolean approved, Long decidedByUserId) {
        RecallRequest request = recallRequestRepository.findById(recallRequestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (request.getStatus() != RecallRequestStatus.PENDING) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Recall request is not pending");
        }

        User decidedBy = userRepository.findById(decidedByUserId)
                .orElseThrow(ResourceNotFoundException::new);

        if (approved) {
            RxOrder order = request.getRxOrder();
            OrderStatusCode status = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
            if (status != OrderStatusCode.PENDING && status != OrderStatusCode.RECEIVED
                    && status != OrderStatusCode.WAITING_BLANK && status != OrderStatusCode.READY_FOR_PRODUCTION) {
                throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
            }
            orderStateMachineService.transition(order.getId(), OrderStatusCode.RETURNED,
                    request.getReason(), decidedByUserId);
        }
        request.setStatus(approved ? RecallRequestStatus.APPROVED : RecallRequestStatus.DECLINED);
        request.setDecidedBy(decidedBy);
        request.setDecidedAt(LocalDateTime.now());

        return recallRequestRepository.save(request);
    }

    @Override
    @Transactional
    public void rejectOrder(Long orderId, String reason, Long actorUserId) {
        orderStateMachineService.transition(orderId, OrderStatusCode.RETURNED, reason, actorUserId);
    }

    @Override
    @Transactional
    public List<RxOrderStage> setOrderStages(Long orderId, List<Long> stageIds, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        User user = userRepository.findById(userId != null ? userId : 1L)
                .orElseThrow(ResourceNotFoundException::new);

        if (stageIds == null || stageIds.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "At least one stage must be selected");
        }

        // Remove previous stages
        rxOrderStageRepository.deleteByIdRxOrderId(orderId);

        for (Long stageId : stageIds) {
            ProductionStage stage = productionStageRepository.findById(stageId)
                    .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Stage not found: " + stageId));

            RxOrderStage os = RxOrderStage.builder()
                    .id(new RxOrderStageId(order.getId(), stage.getId()))
                    .rxOrder(order)
                    .stage(stage)
                    .setBy(user)
                    .build();
            rxOrderStageRepository.save(os);
        }

        return rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(orderId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RxOrderStage> getOrderStages(Long orderId) {
        return rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(orderId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductionStage> getSuggestedStages(Long orderId) {
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);
        boolean hasArCoat = false;
        for (OrderItem item : items) {
            if (item.getLensProduct() != null && item.getLensProduct().getCoating() != null
                    && item.getLensProduct().getCoating().isHasArCoat()) {
                hasArCoat = true;
                break;
            }
        }

        List<Integer> stageNos = hasArCoat ? List.of(1, 2, 3, 4, 5) : List.of(1, 2, 3, 5);
        List<ProductionStage> suggested = new ArrayList<>();
        for (Integer sNo : stageNos) {
            productionStageRepository.findByStageNo(sNo).ifPresent(suggested::add);
        }
        return suggested;
    }
}
