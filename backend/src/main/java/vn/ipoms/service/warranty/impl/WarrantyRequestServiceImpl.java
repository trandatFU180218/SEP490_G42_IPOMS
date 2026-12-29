package vn.ipoms.service.warranty.impl;

import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse.MediaDto;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;
import vn.ipoms.entity.dealer.SalesAssignment;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.dto.request.warranty.UpdateWarrantyRequest;
import vn.ipoms.dto.request.warranty.DeclineChargeableWarrantyRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyRequest;
import vn.ipoms.dto.request.warranty.WarrantyRequestFilter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyRequestSpecifications;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.service.warranty.WarrantyRequestService;
import vn.ipoms.service.warranty.WarrantyTicketService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class WarrantyRequestServiceImpl implements WarrantyRequestService {

    private static final long MAX_WARRANTY_FILE_SIZE = 2L * 1024 * 1024;

    private static final Map<String, String> WARRANTY_MEDIA_TYPES = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "webp", "image/webp",
            "mp4", "video/mp4",
            "mov", "video/quicktime");

    private final WarrantyRequestRepository warrantyRequestRepository;
    private final EntityManager entityManager;
    private final OrderItemRepository orderItemRepository;
    private final DefectGroupRepository defectGroupRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final ProductionJobRepository productionJobRepository;
    private final JobLensRepository jobLensRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final RxOrderStageRepository rxOrderStageRepository;
    private final OrderEyeRepository orderEyeRepository;
    private final BlankRepository blankRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final RxOrderRepository rxOrderRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final WarrantyTicketRepository warrantyTicketRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final EmailService emailService;

    private final RxOrderService rxOrderService;
    private final OrderStateMachineService orderStateMachineService;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final LabOrderService labOrderService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyRequestResponse declineChargeableWarranty(
            Long requestId, DeclineChargeableWarrantyRequest input) {
        if (!SecurityUtils.hasRole("CS")) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (!Objects.equals(input.version(), claim.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        if (claim.getRequestStatus() != WarrantyRequestStatus.ACCEPTED
                || claim.getProcessingStatus() != WarrantyProcessingStatus.CHARGEABLE) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }

        String reason = input.reason().strip();
        cancelUnstartedWarrantyOrders(claim.getId(), reason, actorId);
        claim.setCloseReason(reason);
        claim.setProcessingStatus(WarrantyProcessingStatus.CLOSED);
        warrantyRequestRepository.flush();
        return toVisibleResponse(claim);
    }

    private void cancelUnstartedWarrantyOrders(Long requestId, String reason, Long actorId) {
        List<RxOrder> orders = rxOrderRepository.findByWarrantyRequestIdForUpdate(requestId).stream()
                .filter(order -> !OrderStatusCode.CANCELLED.getId().equals(order.getOrderStatus().getId()))
                .toList();
        Set<Long> cancellableStatusIds = Set.of(
                OrderStatusCode.PENDING.getId(), OrderStatusCode.RETURNED.getId(),
                OrderStatusCode.RECEIVED.getId(), OrderStatusCode.WAITING_BLANK.getId(),
                OrderStatusCode.READY_FOR_PRODUCTION.getId());

        for (RxOrder order : orders) {
            if (!cancellableStatusIds.contains(order.getOrderStatus().getId())
                    || hasWarrantyOrderStartedProduction(order.getId())) {
                throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
            }
        }

        for (RxOrder order : orders) {
            Long statusId = order.getOrderStatus().getId();
            if (OrderStatusCode.PENDING.getId().equals(statusId)
                    || OrderStatusCode.RETURNED.getId().equals(statusId)) {
                order.setCloseReason(reason);
                orderStateMachineService.transition(order.getId(), OrderStatusCode.CANCELLED, reason, actorId);
            } else {
                labOrderService.cancelOrder(order.getId(), Map.of("reason", reason), actorId);
            }
        }
    }

    private boolean hasWarrantyOrderStartedProduction(Long orderId) {
        if (orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(orderId).stream()
                .anyMatch(history -> OrderStatusCode.IN_PROCESS.getId().equals(history.getToStatus().getId()))) {
            return true;
        }
        List<Long> jobIds = productionJobRepository.findByRxOrderId(orderId).stream()
                .map(ProductionJob::getId)
                .toList();
        return !jobIds.isEmpty()
                && stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(jobIds).stream()
                        .anyMatch(stage -> stage.getStartedAt() != null);
    }

    @Override
    public SubmitRxOrderResponse createWarrantyOrder(
            Long warrantyRequestId, CreateWarrantyOrderRequest request) {
        return rxOrderService.submitWarrantyOrder(warrantyRequestId, request);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyRequestResponse submitClaim(CreateWarrantyRequest request, List<MultipartFile> files) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(request.orderId())
                .orElseThrow(ResourceNotFoundException::new);
        requireRequesterScope(order, userId);

        if (!OrderStatusCode.SUCCESS_DELIVERY.getId().equals(order.getOrderStatus().getId())) {
            throw new AppException(ErrorCode.ORDER_NOT_DELIVERED);
        }

        OrderItem item = orderItemRepository.findById(request.itemId())
                .filter(candidate -> order.getId().equals(candidate.getRxOrder().getId()))
                .orElseThrow(ResourceNotFoundException::new);

        List<WarrantyEye> overlappingEyes = switch (request.eye()) {
            case R -> List.of(WarrantyEye.R, WarrantyEye.BOTH);
            case L -> List.of(WarrantyEye.L, WarrantyEye.BOTH);
            case BOTH -> List.of(WarrantyEye.R, WarrantyEye.L, WarrantyEye.BOTH);
        };

        boolean hasRightEye = item.getEyes().stream().anyMatch(eye -> "R".equals(eye.getSide().name()));
        boolean hasLeftEye = item.getEyes().stream().anyMatch(eye -> "L".equals(eye.getSide().name()));
        if ((request.eye() != WarrantyEye.L && !hasRightEye)
                || (request.eye() != WarrantyEye.R && !hasLeftEye)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        warrantyRequestRepository.findFirstByOrderItemIdAndRequestStatusAndEyeInOrderByIdAsc(
                        item.getId(), WarrantyRequestStatus.SUBMITTED, overlappingEyes)
                .ifPresent(open -> {
                    throw new AppException(ErrorCode.WARRANTY_REQUEST_OPEN, open.getRequestCode());
                });

        DefectGroup defectGroup = defectGroupRepository.findByCode(request.defectGroup().strip())
                .filter(DefectGroup::isActive)
                .orElseThrow(ResourceNotFoundException::new);

        validateWarrantyFiles(files);

        User requester = userRepository.getReferenceById(userId);
        WarrantyRequest claim = warrantyRequestRepository.save(WarrantyRequest.builder()
                .requestCode(codeGeneratorService.generateWarrantyRequestCode())
                .orderItem(item)
                .eye(request.eye())
                .defectGroup(defectGroup)
                .description(request.description().strip())
                .oldLensStatus(request.oldLensReturn()
                        ? OldLensStatus.WILL_BE_SENT : OldLensStatus.NOT_SENT)
                .requestStatus(WarrantyRequestStatus.SUBMITTED)
                .requestedBy(requester)
                .build());

        storeWarrantyFiles(claim, requester, files);
        notifyCustomerServiceAfterCommit(claim.getRequestCode(), order.getOrderCode());
        return toVisibleResponse(claim);
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyRequestResponse viewRequest(Long id) {
        WarrantyRequest request = getRequestDetail(id);
        requireViewScope(request);
        WarrantyRequestResponse response = toVisibleResponse(request);
        rxOrderRepository.findFirstByWarrantyRequestIdAndDeletedFalseOrderByIdDesc(id)
                .ifPresent(order -> response.setWarrantyOrder(toWarrantyOrderInfo(order)));
        if (SecurityUtils.hasRole(RoleCode.CS.name())
                && request.getProcessingStatus() == WarrantyProcessingStatus.CHARGEABLE) {
            response.setQuoteBasis(buildQuoteBasis(request));
        }
        return response;
    }

    private WarrantyRequestResponse.QuoteBasis buildQuoteBasis(WarrantyRequest request) {
        OrderItem item = request.getOrderItem();
        LensProduct lens = item.getLensProduct();
        WarrantyEye eye = request.getEye();
        BigDecimal unitPrice = eye == WarrantyEye.BOTH ? lens.getRetailPricePair() : lens.getRetailPricePiece();
        if (unitPrice == null) {
            return null;
        }

        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
        if (eye == WarrantyEye.BOTH) {
            BigDecimal rightPrice = total.divide(BigDecimal.TWO, 0, RoundingMode.DOWN);
            return new WarrantyRequestResponse.QuoteBasis(List.of(
                    new WarrantyRequestResponse.EyePrice(EyeSide.R, rightPrice),
                    new WarrantyRequestResponse.EyePrice(EyeSide.L, total.subtract(rightPrice))), total);
        }

        EyeSide side = eye == WarrantyEye.R ? EyeSide.R : EyeSide.L;
        return new WarrantyRequestResponse.QuoteBasis(
                List.of(new WarrantyRequestResponse.EyePrice(side, total)), total);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyRequestResponse updateRequest(
            Long requestId, UpdateWarrantyRequest input, List<MultipartFile> files) {
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(ResourceNotFoundException::new);
        if (!Objects.equals(input.version(), claim.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        Long orderId = claim.getOrderItem().getRxOrder().getId();
        rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (isWarrantyRequester()) {
            requireRequesterScope(claim.getOrderItem().getRxOrder(), actorId);
            if (claim.getRequestStatus() == WarrantyRequestStatus.SUBMITTED) {
                updateSubmittedClaim(claim, input, orderId);
            } else if (claim.getRequestStatus() == WarrantyRequestStatus.ACCEPTED
                    && claim.getProcessingStatus() == WarrantyProcessingStatus.AWAITING_QC
                    && claim.getQcAt() == null) {
                appendQcClarification(claim, input);
            } else {
                throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
            }
        } else {
            if (!SecurityUtils.hasRole("CS")) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            if (!warrantyTicketRepository.existsByRxOrderId(orderId)) {
                throw new ResourceNotFoundException();
            }
            updateCsNote(claim, input);
        }

        if (SecurityUtils.hasRole("CS")
                && (files != null && !files.isEmpty()
                || input.removeMediaIds() != null && !input.removeMediaIds().isEmpty())) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }
        boolean mediaChanged = updateWarrantyMedia(
                claim, input.removeMediaIds(), files, actorId);
        warrantyRequestRepository.saveAndFlush(claim);
        if (mediaChanged && Objects.equals(input.version(), claim.getVersion())) {
            entityManager.lock(claim, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        }
        return toVisibleResponse(claim);
    }

    private void updateSubmittedClaim(
            WarrantyRequest claim, UpdateWarrantyRequest input, Long orderId) {
        if (input.appendNote() != null) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }

        OrderItem item = claim.getOrderItem();
        //NGHIỆP VỤ CS VÀ PHÍA KHÁCH HÀNG CẦN LÀM RÕ LẠI
        if (input.itemId() != null && !input.itemId().equals(item.getId())) {
            item = orderItemRepository.findWithDetailsById(input.itemId())
                    .filter(candidate -> orderId.equals(candidate.getRxOrder().getId()))
                    .orElseThrow(ResourceNotFoundException::new);
        }
        WarrantyEye eye = input.eye() == null ? claim.getEye() : input.eye();

        if (!item.getId().equals(claim.getOrderItem().getId()) || eye != claim.getEye()) {
            checkUpdatedClaimEye(claim.getId(), item, eye);
            claim.setOrderItem(item);
            claim.setEye(eye);
        }

        if (input.defectGroup() != null) {
            claim.setDefectGroup(defectGroupRepository.findByCode(input.defectGroup().strip())
                    .filter(DefectGroup::isActive)
                    .orElseThrow(ResourceNotFoundException::new));
        }
        if (input.description() != null) {
            claim.setDescription(requireWarrantyDescription(input.description()));
        }
    }

    private void updateCsNote(WarrantyRequest claim, UpdateWarrantyRequest input) {
        if (input.itemId() != null || input.eye() != null
                || input.defectGroup() != null || input.description() != null
                || input.removeMediaIds() != null && !input.removeMediaIds().isEmpty()) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }
        if (claim.getRequestStatus() != WarrantyRequestStatus.SUBMITTED
                && !(claim.getRequestStatus() == WarrantyRequestStatus.ACCEPTED
                && claim.getProcessingStatus() == WarrantyProcessingStatus.AWAITING_QC)) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }
        if (input.appendNote() == null || input.appendNote().isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        String current = claim.getDescription() == null ? "" : claim.getDescription();
        String note = requireWarrantyDescription(input.appendNote());
        String updated = current.isBlank() ? note : current + "\n\n" + note;
        if (updated.length() > 500) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        claim.setDescription(updated);
    }

    private boolean isWarrantyRequester() {
        return SecurityUtils.hasRole("SALES")
                || SecurityUtils.hasRole("DEALER")
                || SecurityUtils.hasRole("BRANCH");
    }

    private void checkUpdatedClaimEye(Long requestId, OrderItem item, WarrantyEye eye) {
        boolean hasRightEye = item.getEyes().stream().anyMatch(row -> "R".equals(row.getSide().name()));
        boolean hasLeftEye = item.getEyes().stream().anyMatch(row -> "L".equals(row.getSide().name()));
        if ((eye != WarrantyEye.L && !hasRightEye)
                || (eye != WarrantyEye.R && !hasLeftEye)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        List<WarrantyEye> overlappingEyes = switch (eye) {
            case R -> List.of(WarrantyEye.R, WarrantyEye.BOTH);
            case L -> List.of(WarrantyEye.L, WarrantyEye.BOTH);
            case BOTH -> List.of(WarrantyEye.R, WarrantyEye.L, WarrantyEye.BOTH);
        };
        warrantyRequestRepository.findOverlappingOpenRequestCodes(
                        item.getId(), requestId, overlappingEyes, PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .ifPresent(code -> {
                    throw new AppException(ErrorCode.WARRANTY_REQUEST_OPEN, code);
                });
    }

    private void appendQcClarification(WarrantyRequest claim, UpdateWarrantyRequest input) {
        if (input.itemId() != null || input.eye() != null || input.defectGroup() != null
                || input.description() != null
                || (input.removeMediaIds() != null && !input.removeMediaIds().isEmpty())) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }

        if (input.appendNote() != null) {
            String updated = claim.getDescription() + "\n\n"
                    + requireWarrantyDescription(input.appendNote());
            if (updated.length() > 500) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            claim.setDescription(updated);
        }
    }

    private String requireWarrantyDescription(String description) {
        if (description.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return description.strip();
    }

    private boolean updateWarrantyMedia(
            WarrantyRequest claim,
            List<Long> removeMediaIds,
            List<MultipartFile> files,
            Long actorId) {
        Set<Long> removeIds = removeMediaIds == null
                ? Set.of()
                : new HashSet<>(removeMediaIds);

        List<Attachment> current = attachmentRepository.findByWarrantyRequestId(claim.getId());
        List<Attachment> removed = current.stream()
                .filter(attachment -> removeIds.contains(attachment.getId()))
                .toList();

        if (removed.size() != removeIds.size()) {
            throw new ResourceNotFoundException();
        }
        if (!files.isEmpty()) {
            validateWarrantyFiles(files);
        }
        if (current.size() - removed.size() + files.size() == 0) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        if (!files.isEmpty()) {
            storeWarrantyFiles(claim, userRepository.getReferenceById(actorId), files);
        }
        if (!removed.isEmpty()) {
            attachmentRepository.deleteAll(removed);
            List<String> removedPaths = removed.stream().map(Attachment::getFileUrl).toList();
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    for (String path : removedPaths) {
                        try {
                            fileStorageService.delete(path);
                        } catch (AppException exception) {
                            log.warn("Could not remove detached warranty evidence: {}", path, exception);
                        }
                    }
                }
            });
        }

        return !files.isEmpty() || !removed.isEmpty();
    }

    @Override
    @Transactional
    public WarrantyRequestResponse markOldLensSentBack(Long requestId, Integer version) {
        return updateOldLensStatus(requestId, OldLensStatus.SENT_BACK, version);
    }

    @Override
    @Transactional
    public WarrantyRequestResponse markOldLensReceived(Long requestId, Integer version) {
        return updateOldLensStatus(requestId, OldLensStatus.RECEIVED_AT_LAB, version);
    }

    @Override
    @Transactional
    public WarrantyRequestResponse requestPhysicalLens(Long requestId, String reason) {
        WarrantyRequest request = warrantyRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        Long orderId = request.getOrderItem().getRxOrder().getId();
        if (!warrantyTicketRepository.existsByRxOrderId(orderId)) {
            throw new ResourceNotFoundException();
        }

        boolean awaitingQc = request.getRequestStatus() == WarrantyRequestStatus.ACCEPTED
                && request.getProcessingStatus() == WarrantyProcessingStatus.AWAITING_QC;
        if (!awaitingQc || request.getOldLensStatus() != OldLensStatus.NOT_SENT) {
            throw new AppException(ErrorCode.OLD_LENS_STATE_CHANGED);
        }
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        // UC-QC-05 step 4.1: keep the reason for CS and inform CS (file 02-qc: "báo CS").
        request.setOldLensStatus(OldLensStatus.WAITING_RETURN);
        request.setPhysicalLensReason(reason.strip());
        request.setPhysicalLensRequestedBy(userRepository.getReferenceById(actorId));
        request.setPhysicalLensRequestedAt(DateTimeUtils.now());
        WarrantyRequest saved = warrantyRequestRepository.saveAndFlush(request);
        notifyCustomerServiceOfPhysicalLensAfterCommit(
                saved.getRequestCode(), request.getOrderItem().getRxOrder().getOrderCode(), saved.getPhysicalLensReason());
        return toVisibleResponse(saved);
    }

    private void notifyCustomerServiceOfPhysicalLensAfterCommit(String requestCode, String orderCode, String reason) {
        List<String> recipients = userRepository.findActiveRecipientsByRoleCode("CS").stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String email : recipients) {
                    try {
                        emailService.send(email, "QC yêu cầu gửi tròng về: " + requestCode,
                                "QC cần tròng thật của yêu cầu " + requestCode + " (đơn " + orderCode
                                        + "). Lý do: " + reason + ". Vui lòng báo đại lý gửi tròng về Lab.",
                                false);
                    } catch (RuntimeException exception) {
                        log.warn("Could not dispatch physical lens notification for {}", requestCode, exception);
                    }
                }
            }
        });
    }

    private WarrantyRequestResponse updateOldLensStatus(
            Long requestId, OldLensStatus targetStatus, Integer version) {
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        WarrantyRequest request = warrantyRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(ResourceNotFoundException::new);
        // UC-CS-06 step 9.1: the request changed while the form was open.
        if (version != null && !Objects.equals(version, request.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        Long orderId = request.getOrderItem().getRxOrder().getId();
        if (!warrantyTicketRepository.existsByRxOrderId(orderId)) {
            throw new ResourceNotFoundException();
        }

        boolean activeRequest = request.getRequestStatus() == WarrantyRequestStatus.SUBMITTED
                || (request.getRequestStatus() == WarrantyRequestStatus.ACCEPTED
                    && request.getProcessingStatus() != WarrantyProcessingStatus.CLOSED);

        boolean allowedTransition = switch (request.getOldLensStatus()) {
            case NOT_SENT, WILL_BE_SENT, WAITING_RETURN -> true;
            case SENT_BACK -> targetStatus == OldLensStatus.RECEIVED_AT_LAB;
            case RECEIVED_AT_LAB -> false;
        };

        if (!activeRequest || !allowedTransition) {
            throw new AppException(ErrorCode.OLD_LENS_STATE_CHANGED);
        }

        request.setOldLensStatus(targetStatus);
        if (targetStatus == OldLensStatus.RECEIVED_AT_LAB) {
            // UC-CS-06 step 7.1: record the receipt time and the CS employee.
            request.setOldLensReceivedBy(userRepository.getReferenceById(actorId));
            request.setOldLensReceivedAt(DateTimeUtils.now());
        }
        return toVisibleResponse(warrantyRequestRepository.saveAndFlush(request));
    }

    @Override
    @Transactional
    public WarrantyRequestResponse cancelOwnRequest(Long id) {
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        WarrantyRequest request = warrantyRequestRepository.findByIdForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);
        requireRequesterScope(request.getOrderItem().getRxOrder(), actorId);
        if (!actorId.equals(request.getRequestedBy().getId())) {
            throw new ResourceNotFoundException();
        }
        if (request.getRequestStatus() != WarrantyRequestStatus.SUBMITTED) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_LOCKED);
        }

        request.setRequestStatus(WarrantyRequestStatus.CANCELLED);
        request.setClosedAt(DateTimeUtils.now());
        return toVisibleResponse(warrantyRequestRepository.saveAndFlush(request));
    }

    @Override
    @Transactional(readOnly = true)
    public EvidenceFile loadEvidence(Long requestId, Long attachmentId) {
        requireViewScope(getRequestDetail(requestId));
        Attachment attachment = attachmentRepository.findByIdAndWarrantyRequestId(attachmentId, requestId)
                .orElseThrow(ResourceNotFoundException::new);

        String mediaType = attachment.getMimeType();
        if (mediaType == null || !WARRANTY_MEDIA_TYPES.containsValue(mediaType.toLowerCase(Locale.ROOT))) {
            throw new ResourceNotFoundException();
        }
        return new EvidenceFile(fileStorageService.load(attachment.getFileUrl()),
                attachment.getFileName(), mediaType);
    }

    private void requireViewScope(WarrantyRequest request) {
        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        if (!isWarrantyStaff()) {
            requireRequesterScope(request.getOrderItem().getRxOrder(), actorId);
        }
    }

    private boolean isWarrantyStaff() {
        return SecurityUtils.hasRole("CS") || SecurityUtils.hasRole("QC")
                || SecurityUtils.hasRole("LAB_LEADER");
    }

    private WarrantyRequestResponse toVisibleResponse(WarrantyRequest request) {
        List<MediaDto> media = attachmentRepository.findByWarrantyRequestId(request.getId()).stream()
                .map(attachment -> new MediaDto(
                        attachment.getId(),
                        attachment.getMimeType() != null
                                && attachment.getMimeType().toLowerCase(Locale.ROOT).startsWith("video/")
                                ? "VIDEO" : "IMAGE",
                        AppConstants.API_V1 + "/warranty-requests/" + request.getId()
                                + "/media/" + attachment.getId()))
                .toList();
        Long originalOrderId = request.getOrderItem().getRxOrder().getId();
        LocalDateTime originalDeliveredAt = deliveryItemRepository
                .findLatestSuccessfulDeliveryAt(originalOrderId, DeliveryStatus.SUCCESS)
                .orElse(null);

        WarrantyTicket activeTicket = warrantyTicketRepository
                .findByRxOrderId(originalOrderId).orElse(null);
        WarrantyRequestResponse response =
                WarrantyRequestResponse.from(request, media, originalDeliveredAt, activeTicket);
        response.setRepeatClaim(isRepeatClaim(request, warrantyRequestRepository
                .findNonCancelledByOrderItemIds(List.of(request.getOrderItem().getId()))));
        return isWarrantyStaff() ? response : response.hideInternalInspection();
    }

    /** The "-BH" order of a request with its status, so the screens know whether a live one exists. */
    private static WarrantyRequestResponse.WarrantyOrderInfo toWarrantyOrderInfo(RxOrder order) {
        return new WarrantyRequestResponse.WarrantyOrderInfo(order.getId(), order.getOrderCode(),
                order.getOrderStatus() == null ? null : order.getOrderStatus().getCode());
    }

    private void notifyCustomerServiceAfterCommit(String requestCode, String orderCode) {
        List<String> recipients = userRepository.findActiveRecipientsByRoleCode("CS").stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String email : recipients) {
                    try {
                        emailService.send(email, "Yêu cầu bảo hành mới " + requestCode,
                                "Yêu cầu " + requestCode + " của đơn " + orderCode + " đang chờ CS tiếp nhận.",
                                false);
                    } catch (RuntimeException exception) {
                        log.warn("Could not dispatch warranty notification for {}", requestCode, exception);
                    }
                }
            }
        });
    }

    private void requireRequesterScope(RxOrder order, Long userId) {
        Long dealerId = order.getDealer().getId();

        if (SecurityUtils.hasRole("BRANCH")) {
            if (order.getBranch() != null
                    && SecurityUtils.getCurrentDealerScope().filter(dealerId::equals).isPresent()
                    && SecurityUtils.getCurrentBranchScope()
                            .filter(order.getBranch().getId()::equals).isPresent()) {
                return;
            }
        } else if (SecurityUtils.hasRole("DEALER")) {
            if (SecurityUtils.getCurrentDealerScope().filter(dealerId::equals).isPresent()) {
                return;
            }
        } else if (SecurityUtils.hasRole("SALES")
                && salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(
                        dealerId, userId)) {
            return;
        }

        throw new ResourceNotFoundException();
    }

    private void validateWarrantyFiles(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty() || file.getSize() > MAX_WARRANTY_FILE_SIZE) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }

            String filename = file.getOriginalFilename();
            if (filename == null || filename.length() > 255
                    || filename.contains("/") || filename.contains("\\")) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }

            int extensionStart = filename.lastIndexOf('.');
            if (extensionStart < 1) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }

            String extension = filename.substring(extensionStart + 1).toLowerCase(Locale.ROOT);
            String expectedType = WARRANTY_MEDIA_TYPES.get(extension);
            if (expectedType == null || !expectedType.equalsIgnoreCase(file.getContentType())) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
        }
    }

    private void storeWarrantyFiles(WarrantyRequest claim, User requester, List<MultipartFile> files) {
        List<String> storedPaths = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }

                for (String path : storedPaths) {
                    try {
                        fileStorageService.delete(path);
                    } catch (AppException exception) {
                        log.warn("Could not remove rolled-back warranty evidence: {}", path, exception);
                    }
                }
            }
        });

        for (MultipartFile file : files) {
            String path = fileStorageService.store(file, "warranty-requests/" + claim.getId());
            storedPaths.add(path);
            attachmentRepository.save(Attachment.builder()
                    .warrantyRequest(claim)
                    .uploadedBy(requester)
                    .fileUrl(path)
                    .fileName(file.getOriginalFilename())
                    .mimeType(file.getContentType())
                    .fileSize(Math.toIntExact(file.getSize()))
                    .build());
        }
    }

    @Override
    @Transactional
    public WarrantyRequestResponse acceptClaim(Long requestId) {
        Long csUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getRequestStatus() != WarrantyRequestStatus.SUBMITTED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Claim is not in submitted status");
        }

        User csUser = userRepository.findById(csUserId)
                .orElseThrow(ResourceNotFoundException::new);

        claim.setRequestStatus(WarrantyRequestStatus.ACCEPTED);
        claim.setProcessingStatus(WarrantyProcessingStatus.AWAITING_QC);
        claim.setReceivedBy(csUser);
        claim.setReceivedAt(DateTimeUtils.now());

        warrantyRequestRepository.saveAndFlush(claim);
        return viewRequest(requestId);
    }

    @Override
    @Transactional
    public WarrantyRequestResponse rejectClaim(Long requestId, String rejectReason) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getRequestStatus() != WarrantyRequestStatus.SUBMITTED) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        if (rejectReason == null || rejectReason.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Reject reason is required");
        }

        claim.setRequestStatus(WarrantyRequestStatus.REJECTED_BY_CS);
        claim.setCsRejectReason(rejectReason);
        claim.setClosedAt(DateTimeUtils.now());

        warrantyRequestRepository.saveAndFlush(claim);
        return viewRequest(requestId);
    }

    @Override
    @Transactional
    public WarrantyRequestResponse qcInspectClaim(
            Long requestId, QcInspectClaimRequest request) {
        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (!Objects.equals(request.getVersion(), claim.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        if (claim.getRequestStatus() != WarrantyRequestStatus.ACCEPTED
                || claim.getProcessingStatus() != WarrantyProcessingStatus.AWAITING_QC) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Claim is not awaiting QC inspection");
        }
        // UC-QC-05: once QC asked for the physical lens, the result waits until CS records "Received at lab".
        if (claim.getOldLensStatus() == OldLensStatus.WAITING_RETURN
                || claim.getOldLensStatus() == OldLensStatus.SENT_BACK) {
            throw new AppException(ErrorCode.OLD_LENS_STATE_CHANGED);
        }
        // GBR-CS-02: a repeat claim is free of charge only once the old lens is back at the lab.
        if (request.getResult() == WarrantyResult.FREE
                && claim.getOldLensStatus() != OldLensStatus.RECEIVED_AT_LAB
                && isRepeatClaim(claim, warrantyRequestRepository.findNonCancelledByOrderItemIds(
                        List.of(claim.getOrderItem().getId())))) {
            throw new AppException(ErrorCode.WARRANTY_OLD_LENS_REQUIRED_FOR_FREE);
        }
        String rejectReason = request.getRejectReason() == null ? "" : request.getRejectReason().strip();
        if (request.getResult() == WarrantyResult.REJECTED
                && (rejectReason.isEmpty() || rejectReason.length() > 255)) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED, List.of(
                    new ErrorResponse.FieldViolation("rejectReason", "Enter a reject reason of at most 255 characters.")));
        }

        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        Employee qc = employeeRepository.findByUserId(userId)
                .orElseThrow(ResourceNotFoundException::new);

        claim.setQcConclusion(request.getQcConclusion());
        claim.setFaultAttribution(request.getFaultAttribution());
        claim.setAgreedWithLabLeader(request.isAgreedWithLabLeader());
        claim.setWarrantyResult(request.getResult());
        claim.setQcBy(qc);
        claim.setQcAt(DateTimeUtils.now());

        switch (request.getResult()) {
            case FREE -> claim.setProcessingStatus(WarrantyProcessingStatus.APPROVED_FREE);
            case CHARGEABLE -> claim.setProcessingStatus(WarrantyProcessingStatus.CHARGEABLE);
            default -> {
                // REJECTED is final (file 00 §5, 03/12/2026): it never moves on to CLOSED.
                claim.setProcessingStatus(WarrantyProcessingStatus.REJECTED);
                claim.setCloseReason(rejectReason);
                claim.setClosedAt(DateTimeUtils.now());
            }
        }
        warrantyRequestRepository.flush();

        // Free of charge: the "-BH" order is made in the same transaction; if it fails the QC result rolls back.
        if (request.getResult() == WarrantyResult.FREE) {
            rxOrderService.createFreeWarrantyOrder(claim.getId(), userId);
        }
        return viewRequest(claim.getId());
    }

    /**
     * Lab Leader: the free "-BH" order of an APPROVED_FREE request that has no live one yet (made before
     * this flow, or its order was cancelled). Calling it again returns the same order.
     */
    @Override
    @Transactional
    public WarrantyRequestResponse createFreeWarrantyOrder(Long requestId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        rxOrderService.createFreeWarrantyOrder(requestId, userId);
        return viewRequest(requestId);
    }

    /**
     * GBR-CS-02: an earlier request on the same order item and an overlapping eye, whatever its result,
     * except the ones the sender cancelled (the siblings are already without CANCELLED).
     */
    public static boolean isRepeatClaim(WarrantyRequest claim, List<WarrantyRequest> siblings) {
        return siblings.stream().anyMatch(other -> other.getId() < claim.getId()
                && other.getOrderItem().getId().equals(claim.getOrderItem().getId())
                && eyesOverlap(other.getEye(), claim.getEye()));
    }

    private static boolean eyesOverlap(WarrantyEye first, WarrantyEye second) {
        return first == WarrantyEye.BOTH || second == WarrantyEye.BOTH || first == second;
    }

    /** Old REUSE_ORIGINAL flow, no longer mapped to an endpoint. // PENDING(A3, B6): remove once confirmed. */
    @Deprecated
    @Override
    @Transactional
    public ProductionJob approveWarrantyRemake(Long requestId, String newJobNo, Long labLeaderUserId) {
        WarrantyRequest claim = warrantyRequestRepository.findById(requestId)
                .orElseThrow(ResourceNotFoundException::new);

        if (claim.getProcessingStatus() != WarrantyProcessingStatus.APPROVED_FREE) {
            throw new AppException(
                    ErrorCode.BAD_REQUEST,
                    "Only free warranty requests can be released through this endpoint");
        }

        User labLeader = userRepository.findById(labLeaderUserId)
                .orElseThrow(ResourceNotFoundException::new);

        // Find active job to obtain the route
        List<ProductionJob> jobs = productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(claim.getOrderItem().getId());
        if (jobs.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "No previous production job found for this order item");
        }
        ProductionJob latestJob = jobs.get(jobs.size() - 1);

        ProductionJob warrantyRemakeJob = ProductionJob.builder()
                .orderItem(claim.getOrderItem())
                .jobNo(newJobNo)
                .attemptNo(latestJob.getAttemptNo() + 1)
                .attemptType(AttemptType.WARRANTY_REMAKE)
                .warrantyRequest(claim)
                .jobActive(true)
                .status(ProductionJobStatus.ACTIVE)
                .approvedBy(labLeader)
                .build();

        ProductionJob savedJob = productionJobRepository.save(warrantyRemakeJob);

        // Resolve blank from latest job lenses or compatible
        List<JobLens> parentLenses = jobLensRepository.findByProductionJobId(latestJob.getId());
        Blank defaultBlank = parentLenses.isEmpty() || parentLenses.get(0).getBlank() == null
                ? blankRepository.findCompatibleBlanks(claim.getOrderItem().getLensProduct().getId()).stream().findFirst().orElse(null)
                : parentLenses.get(0).getBlank();

        // Create JobLens
        List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(claim.getOrderItem().getId());
        for (OrderEye eye : eyes) {
            JobLens lens = JobLens.builder()
                    .productionJob(savedJob)
                    .orderEye(eye)
                    .blank(defaultBlank)
                    .lensStatus(LensStatus.IN_PRODUCTION)
                    .build();
            jobLensRepository.save(lens);
        }

        // Initialize StageExecution from parent job (deduplicated by seq) or order stages
        List<StageExecution> parentStages = StageExecutionPolicy.currentRows(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(latestJob.getId()), StageExecutionPolicy.EYE_BOTH);
        if (!parentStages.isEmpty()) {
            for (StageExecution pe : parentStages) {
                StageExecution exec = StageExecution.builder()
                        .productionJob(savedJob)
                        .stage(pe.getStage())
                        .seq(pe.getSeq())
                        .status(StageExecutionStatus.NOT_STARTED)
                        .build();
                stageExecutionRepository.save(exec);
            }
        } else {
            List<RxOrderStage> orderStages = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(claim.getOrderItem().getRxOrder().getId());
            int seq = 1;
            for (RxOrderStage os : orderStages) {
                StageExecution exec = StageExecution.builder()
                        .productionJob(savedJob)
                        .stage(os.getStage())
                        .seq(seq++)
                        .status(StageExecutionStatus.NOT_STARTED)
                        .build();
                stageExecutionRepository.save(exec);
            }
        }

        claim.setProcessingStatus(WarrantyProcessingStatus.IN_PRODUCTION);
        claim.setReleasedBy(labLeader);
        claim.setReleasedAt(LocalDateTime.now());
        warrantyRequestRepository.save(claim);

        return savedJob;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WarrantyRequestResponse> searchRequests(
            WarrantyRequestFilter filter, Pageable pageable) {
        Specification<WarrantyRequest> spec = WarrantyRequestSpecifications.match(filter);
        if (isWarrantyStaff()) {
            return mapRequestPage(warrantyRequestRepository.findAll(spec, pageable), true);
        }

        Long actorId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        Specification<WarrantyRequest> scope = (root, query, builder) -> {
            var order = root.get("orderItem").get("rxOrder");
            var dealerId = order.get("dealer").get("id");
            if (SecurityUtils.hasRole("BRANCH")) {
                Long branchId = SecurityUtils.getCurrentBranchScope()
                        .orElseThrow(ResourceNotFoundException::new);
                Long branchDealerId = SecurityUtils.getCurrentDealerScope()
                        .orElseThrow(ResourceNotFoundException::new);
                return builder.and(builder.equal(order.get("branch").get("id"), branchId),
                        builder.equal(dealerId, branchDealerId));
            }
            if (SecurityUtils.hasRole("DEALER")) {
                Long ownDealerId = SecurityUtils.getCurrentDealerScope()
                        .orElseThrow(ResourceNotFoundException::new);
                return builder.equal(dealerId, ownDealerId);
            }
            if (SecurityUtils.hasRole("SALES")) {
                var assignment = query.subquery(Long.class);
                var row = assignment.from(SalesAssignment.class);
                assignment.select(row.get("id")).where(builder.equal(row.get("dealer").get("id"), dealerId),
                        builder.equal(row.get("salesEmployee").get("user").get("id"), actorId),
                        builder.isNull(row.get("endAt")));
                return builder.exists(assignment);
            }
            return builder.disjunction();
        };
        return mapRequestPage(warrantyRequestRepository.findAll(scope.and(spec), pageable), false);
    }

    private Page<WarrantyRequestResponse> mapRequestPage(
            Page<WarrantyRequest> requests, boolean staff) {
        List<Long> orderIds = requests.getContent().stream()
                .map(request -> request.getOrderItem().getRxOrder().getId())
                .distinct()
                .toList();

        Map<Long, LocalDateTime> deliveredAtByOrder = new HashMap<>();
        Map<Long, WarrantyTicket> activeTicketsByOrder = new HashMap<>();
        if (!orderIds.isEmpty()) {
            for (WarrantyTicket ticket : warrantyTicketRepository.findByRxOrderIdIn(orderIds)) {
                activeTicketsByOrder.put(ticket.getRxOrder().getId(), ticket);
            }
            for (var row : deliveryItemRepository.findLatestSuccessfulDeliveryDates(
                    orderIds, DeliveryStatus.SUCCESS)) {
                deliveredAtByOrder.put(row.getOrderId(), row.getDeliveredAt());
            }
        }

        // The "-BH" order of each request, as on the request detail (newest wins).
        Map<Long, WarrantyRequestResponse.WarrantyOrderInfo> warrantyOrderByRequest = new HashMap<>();
        List<Long> requestIds = requests.getContent().stream().map(WarrantyRequest::getId).toList();
        if (!requestIds.isEmpty()) {
            for (RxOrder order : rxOrderRepository.findByWarrantyRequestIdInAndDeletedFalseOrderByIdAsc(requestIds)) {
                warrantyOrderByRequest.put(order.getWarrantyRequest().getId(), toWarrantyOrderInfo(order));
            }
        }

        // GBR-CS-02 repeat-claim flag for the whole page in one query.
        List<Long> itemIds = requests.getContent().stream()
                .map(request -> request.getOrderItem().getId())
                .distinct()
                .toList();
        List<WarrantyRequest> siblings = itemIds.isEmpty()
                ? List.of()
                : warrantyRequestRepository.findNonCancelledByOrderItemIds(itemIds);

        return requests.map(request -> {
            Long orderId = request.getOrderItem().getRxOrder().getId();
            WarrantyRequestResponse response = WarrantyRequestResponse.from(
                    request, List.of(), deliveredAtByOrder.get(orderId), activeTicketsByOrder.get(orderId));
            response.setRepeatClaim(isRepeatClaim(request, siblings));
            WarrantyRequestResponse visible = staff ? response : response.hideInternalInspection();
            visible.setWarrantyOrder(warrantyOrderByRequest.get(request.getId()));
            return visible;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyRequest getRequestDetail(Long requestId) {
        return warrantyRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(ResourceNotFoundException::new);
    }
}
