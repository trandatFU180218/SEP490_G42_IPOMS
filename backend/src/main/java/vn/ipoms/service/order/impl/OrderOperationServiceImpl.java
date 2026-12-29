package vn.ipoms.service.order.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.RoleCode;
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
import vn.ipoms.infrastructure.mail.EmailService;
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
import vn.ipoms.util.DateTimeUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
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
    private final EmailService emailService;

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
                .createdBy(actorUserId)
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

        RecallRequest saved;
        try {
            saved = recallRequestRepository.save(request);
        } catch (DataAccessException exception) {
            log.error("Could not save the recall request of order {}", order.getOrderCode(), exception);
            throw new AppException(ErrorCode.RECALL_SAVE_FAILED);
        }

        // GBR-DE-03: CS is told about the request once it is saved.
        String orderCode = order.getOrderCode();
        notifyCustomerServiceAfterCommit("Yêu cầu thu hồi đơn " + orderCode,
                "Đơn " + orderCode + " có yêu cầu thu hồi đang chờ xử lý. Lý do: " + reason);
        return saved;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RecallRequest decideRecallRequest(
            Long recallRequestId, boolean approved, String note, Long decidedByUserId) {
        Long orderId = recallRequestRepository.findOrderIdByRequestId(recallRequestId)
                .orElseThrow(ResourceNotFoundException::new);
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);
        RecallRequest request = recallRequestRepository.findById(recallRequestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (request.getStatus() != RecallRequestStatus.PENDING) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        User decidedBy = userRepository.findById(decidedByUserId)
                .orElseThrow(ResourceNotFoundException::new);

        if (approved) {
            checkRecallCanBeAccepted(order);
            orderStateMachineService.transition(
                    orderId, OrderStatusCode.RETURNED, request.getReason(), decidedByUserId);
            request.setStatus(RecallRequestStatus.APPROVED);
            request.setDecisionNote(null);
        } else {
            String reason = note == null ? "" : note.strip();
            if (reason.isEmpty() || reason.length() > 255) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            request.setStatus(RecallRequestStatus.DECLINED);
            request.setDecisionNote(reason);
        }

        request.setDecidedBy(decidedBy);
        request.setDecidedAt(DateTimeUtils.now());

        RecallRequest saved = recallRequestRepository.save(request);
        notifyRecallDecisionAfterCommit(saved, order.getOrderCode());
        return saved;
    }

    private void checkRecallCanBeAccepted(RxOrder order) {
        OrderStatusCode status = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        switch (status) {
            case PENDING, RECEIVED, WAITING_BLANK, READY_FOR_PRODUCTION -> {
                return;
            }
            case IN_PROCESS, READY_TO_DELIVERY, ON_DELIVERING,
                    SUCCESS_DELIVERY, FAIL_DELIVERY, WARRANTY_IN_PROGRESS ->
                    throw new AppException(ErrorCode.RECALL_PRODUCTION_STARTED, order.getOrderCode());
            default -> throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
    }

    private void notifyRecallDecisionAfterCommit(RecallRequest request, String orderCode) {
        String email = request.getRequestedBy() == null ? null : request.getRequestedBy().getEmail();
        if (email == null || email.isBlank()) {
            return;
        }

        boolean approved = request.getStatus() == RecallRequestStatus.APPROVED;
        String subject = "Kết quả yêu cầu thu hồi đơn " + orderCode;
        String body = approved
                ? "Yêu cầu thu hồi đã được chấp nhận. Bạn có thể sửa và gửi lại đơn " + orderCode + "."
                : "Yêu cầu thu hồi đơn " + orderCode + " đã bị từ chối. Lý do: " + request.getDecisionNote();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    emailService.send(email, subject, body, false);
                } catch (RuntimeException exception) {
                    log.warn("Could not dispatch recall decision for order {}", orderCode, exception);
                }
            }
        });
    }

    @Override
    @Transactional
    public void rejectOrder(Long orderId, String reason, Long actorUserId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        String statusCode = order.getOrderStatus() != null ? order.getOrderStatus().getCode() : null;
        boolean canReturnFromReceived = OrderStatusCode.RECEIVED.name().equalsIgnoreCase(statusCode)
                && !cannotProduceReportRepository.findByRxOrderId(orderId).isEmpty();
        boolean canReturnFromWaitingBlank = OrderStatusCode.WAITING_BLANK.name().equalsIgnoreCase(statusCode);
        // A free "-BH" order is never returned to the dealer: the Lab Leader cancels it (file 00 §5, 03/12/2026).
        boolean freeWarrantyOrder = order.getWarrantyRequest() != null
                && order.getWarrantyRequest().getWarrantyResult() == vn.ipoms.entity.enums.WarrantyResult.FREE;
        if ((!canReturnFromReceived && !canReturnFromWaitingBlank)
                || freeWarrantyOrder
                || order.isHoldCredit()
                || order.isHoldDiscount()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        if (recallRequestRepository.findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING).isPresent()) {
            throw new AppException(ErrorCode.RECALL_PENDING);
        }

        String trimmedReason = reason == null ? "" : reason.trim();
        if (trimmedReason.isEmpty() || trimmedReason.length() > 255) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Close reason is required (max 255 characters).");
        }

        order.setCloseReason(trimmedReason);
        rxOrderRepository.save(order);
        orderStateMachineService.transition(orderId, OrderStatusCode.RETURNED, trimmedReason, actorUserId);
    }

    @Override
    @Transactional
    public void withdrawOrder(RxOrder order, String reason, Long actorUserId) {
        orderStateMachineService.transition(order.getId(), OrderStatusCode.CANCELLED, reason, actorUserId);

        String orderCode = order.getOrderCode();
        notifyCustomerServiceAfterCommit("Đơn " + orderCode + " đã được rút",
                "Người đặt đã rút đơn bị trả về " + orderCode + ". Lý do: " + reason);
    }

    private void notifyCustomerServiceAfterCommit(String subject, String body) {
        List<String> recipients = userRepository.findActiveRecipientsByRoleCode(RoleCode.CS.name()).stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String email : recipients) {
                    try {
                        emailService.send(email, subject, body, false);
                    } catch (RuntimeException exception) {
                        log.warn("Could not dispatch the CS notification '{}'", subject, exception);
                    }
                }
            }
        });
    }

    @Override
    @Transactional
    public List<RxOrderStage> setOrderStages(Long orderId, List<Long> stageIds, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        User user = userRepository.findById(userId)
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
