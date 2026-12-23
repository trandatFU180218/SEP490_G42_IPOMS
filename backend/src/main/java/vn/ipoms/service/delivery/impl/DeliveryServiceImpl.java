package vn.ipoms.service.delivery.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.delivery.CreateShipmentRequest;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.delivery.DeliveryItemId;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.delivery.DeliveryRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.delivery.DeliveryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.CancelledOrderLine;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.service.finance.PrepaymentAllocationService;
import vn.ipoms.util.DateTimeUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class DeliveryServiceImpl implements DeliveryService {

    private static final Set<String> PROOF_IMAGE_TYPES =
            Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_PROOF_FILE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_FAILURE_REASON_LENGTH = 255;
    /** UC-CS-08: orders that may get a delivery (a failed one is sent again). */
    private static final Set<OrderStatusCode> SHIPPABLE_STATUSES = EnumSet.of(
            OrderStatusCode.READY_TO_DELIVERY, OrderStatusCode.ON_DELIVERING, OrderStatusCode.FAIL_DELIVERY);
    /** Lens statuses of a pair that can go out (or already went out) in a delivery. */
    private static final Set<LensStatus> DELIVERABLE_LENS = EnumSet.of(LensStatus.READY_TO_DELIVERY, LensStatus.DELIVERED);
    /** Deliveries whose pairs are no longer available to send. */
    private static final List<DeliveryStatus> PAIRS_SENT_STATUSES =
            List.of(DeliveryStatus.ON_DELIVERING, DeliveryStatus.SUCCESS);

    private final DeliveryRepository deliveryRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final OrderStateMachineService orderStateMachineService;
    private final WarrantyTicketService warrantyTicketService;
    private final PrepaymentAllocationService prepaymentAllocationService;
    private final RxOrderRepository rxOrderRepository;
    private final WarrantyTicketRepository warrantyTicketRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final JobLensRepository jobLensRepository;

    @Override
    @Transactional
    public Delivery createShipment(List<CreateShipmentRequest.Item> lines, String deliveryMethod,
            String shipperName, String waybillNo, Long csUserId) {
        if (csUserId == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (lines == null || lines.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "At least one order item is required for delivery");
        }

        // Lock the order first: a double submit waits here and then sees the pairs already sent.
        Long orderId = orderItemRepository.findById(lines.get(0).orderItemId())
                .orElseThrow(ResourceNotFoundException::new).getRxOrder().getId();
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);
        OrderStatusCode status = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        if (!SHIPPABLE_STATUSES.contains(status)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        List<ShipmentLine> shipment = shipmentLines(orderId, status, lines);

        String shipmentNo = codeGeneratorService.generateShipmentNo();
        Delivery savedDelivery = deliveryRepository.save(Delivery.builder()
                .shipmentNo(shipmentNo)
                .deliveryMethod(deliveryMethod != null ? deliveryMethod : "COURIER")
                .shipperName(shipperName)
                .waybillNo(waybillNo)
                .status(DeliveryStatus.ON_DELIVERING)
                .createdBy(csUserId)
                .build());

        for (ShipmentLine line : shipment) {
            deliveryItemRepository.save(DeliveryItem.builder()
                    .id(new DeliveryItemId(savedDelivery.getId(), line.item().getId()))
                    .delivery(savedDelivery)
                    .orderItem(line.item())
                    .pairQty(line.pairQty())
                    .build());
        }

        // First delivery only: freezes the debt start and the payment term (skipped when already set).
        prepaymentAllocationService.onFirstDelivery(orderId, DateTimeUtils.now());
        if (status != OrderStatusCode.ON_DELIVERING) {
            orderStateMachineService.transition(
                    orderId, OrderStatusCode.ON_DELIVERING, "Shipment dispatched: " + shipmentNo, csUserId);
        }
        return savedDelivery;
    }

    private record ShipmentLine(OrderItem item, int pairQty) {
    }

    /**
     * DR-13: a cancelled line (UC-LL-08 lenses CANCELLED) is never sent. When the order is not Ready to Delivery as a
     * whole (On Delivering / Fail Delivery), the lenses of the line's active jobs must be Ready to Delivery, or
     * Delivered for the pairs already sent.
     */
    private void requireDeliverable(OrderItem item, OrderStatusCode orderStatus) {
        List<JobLens> lenses = jobLensRepository.findByProductionJobOrderItemId(item.getId());
        List<JobLens> effective = StageExecutionPolicy.effectiveLenses(lenses);
        if (CancelledOrderLine.isCancelled(lenses)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        if (orderStatus != OrderStatusCode.READY_TO_DELIVERY
                && (effective.isEmpty() || !effective.stream().allMatch(lens -> DELIVERABLE_LENS.contains(lens.getLensStatus())))) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
    }

    /**
     * Each line must belong to the order, appear once and ship 1..remaining pairs, where remaining excludes
     * pairs in deliveries on the way or delivered; pairs of a failed delivery can be sent again.
     */
    private List<ShipmentLine> shipmentLines(
            Long orderId, OrderStatusCode orderStatus, List<CreateShipmentRequest.Item> lines) {
        List<ShipmentLine> result = new ArrayList<>(lines.size());
        Set<Long> seen = new HashSet<>();
        for (CreateShipmentRequest.Item line : lines) {
            if (line == null || line.orderItemId() == null || !seen.add(line.orderItemId())) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Each order item is listed once");
            }
            OrderItem item = orderItemRepository.findById(line.orderItemId())
                    .orElseThrow(ResourceNotFoundException::new);
            if (!orderId.equals(item.getRxOrder().getId())) {
                throw new AppException(ErrorCode.BAD_REQUEST, "All order items must belong to one order");
            }
            requireDeliverable(item, orderStatus);
            long remaining = item.getQuantity() - deliveryItemRepository
                    .sumPairQtyByOrderItemIdAndDeliveryStatusIn(item.getId(), PAIRS_SENT_STATUSES);
            int pairQty = line.pairQty() == null ? (int) Math.max(remaining, 0) : line.pairQty();
            if (pairQty < 1 && line.pairQty() != null) {
                throw new AppException(ErrorCode.BAD_REQUEST, "pairQty must be at least 1");
            }
            if (pairQty < 1 || pairQty > remaining) {
                throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
            }
            result.add(new ShipmentLine(item, pairQty));
        }
        return result;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Delivery updateDeliveryResult(
            Long deliveryId, boolean success, String failReason, Long confirmedByUserId) {
        if (success) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        return recordFailure(deliveryId, failReason, confirmedByUserId);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Delivery recordSuccess(
            Long deliveryId, Instant deliveredAt, List<MultipartFile> files, Long confirmedByUserId) {
        if (deliveredAt == null || deliveredAt.isAfter(Instant.now())
                || files == null || files.isEmpty()
                || files.stream().anyMatch(this::invalidProofPhoto)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Delivery delivery = lockPendingDelivery(deliveryId);
        List<RxOrder> orders = lockDeliveringOrders(deliveryId);
        User confirmedBy = requireConfirmer(confirmedByUserId);

        saveProofPhotos(delivery, confirmedBy, files);
        delivery.setConfirmedBy(confirmedBy);
        delivery.setDeliveredAt(DateTimeUtils.toLocalDateTime(deliveredAt));
        delivery.setStatus(DeliveryStatus.SUCCESS);
        deliveryRepository.saveAndFlush(delivery);

        for (RxOrder order : orders) {
            Long orderId = order.getId();
            OrderStatusCode settled = settleOrderStatus(orderId, "Shipment successfully delivered",
                    "Shipment delivered; some pairs are still to be sent", confirmedByUserId);
            if (settled != OrderStatusCode.SUCCESS_DELIVERY) {
                continue;
            }
            if (order.getWarrantyRequest() == null && !warrantyTicketRepository.existsByRxOrderId(orderId)) {
                warrantyTicketService.createWarrantyTicket(orderId, WarrantyTicketSource.AUTO, null);
            } else {
                // UC-CS-03 Step 10.2: a "-BH" order or an original order with a ticket delivers a warranty remake.
                warrantyTicketService.closeRequestsForDeliveredRemake(orderId);
            }
        }
        return delivery;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Delivery recordFailure(Long deliveryId, String reason, Long confirmedByUserId) {
        String failureReason = reason == null ? "" : reason.strip();
        if (failureReason.isEmpty() || failureReason.length() > MAX_FAILURE_REASON_LENGTH) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Delivery delivery = lockPendingDelivery(deliveryId);
        List<RxOrder> orders = lockDeliveringOrders(deliveryId);
        delivery.setConfirmedBy(requireConfirmer(confirmedByUserId));
        delivery.setStatus(DeliveryStatus.FAILED);
        delivery.setFailReason(failureReason);
        Delivery saved = deliveryRepository.saveAndFlush(delivery);

        for (RxOrder order : orders) {
            settleOrderStatus(order.getId(), failureReason, failureReason, confirmedByUserId);
        }
        return saved;
    }

    /**
     * UC-CS-03 / DR-13: order status after a delivery result. Every pair delivered (cancelled lines excluded) → Success
     * Delivery; otherwise another delivery still on the way → On Delivering; otherwise pairs of a failed delivery left
     * → Fail Delivery; otherwise the pairs left were never sent → On Delivering (Step 10.1). Same status → no change.
     * Returns the status of the order after the call.
     */
    private OrderStatusCode settleOrderStatus(Long orderId, String deliveredReason, String notDeliveredReason,
            Long actorUserId) {
        OrderStatusCode target;
        String reason;
        List<Long> undelivered = undeliveredLineIds(orderId);
        if (undelivered.isEmpty()) {
            target = OrderStatusCode.SUCCESS_DELIVERY;
            reason = deliveredReason;
        } else if (deliveryItemRepository.countDeliveriesByOrderIdAndStatus(orderId, DeliveryStatus.ON_DELIVERING) > 0
                || !deliveryItemRepository.existsByOrderItemIdInAndDeliveryStatus(undelivered, DeliveryStatus.FAILED)) {
            target = OrderStatusCode.ON_DELIVERING;
            reason = notDeliveredReason;
        } else {
            target = OrderStatusCode.FAIL_DELIVERY;
            reason = notDeliveredReason;
        }
        orderStateMachineService.transition(orderId, target, reason, actorUserId);
        return target;
    }

    /** Lines of the order with pairs not yet delivered successfully, cancelled lines (UC-LL-08) left out. */
    private List<Long> undeliveredLineIds(Long orderId) {
        return deliveryItemRepository.findItemIdsWithUndeliveredPairs(orderId, DeliveryStatus.SUCCESS).stream()
                .filter(itemId -> !CancelledOrderLine.isCancelled(jobLensRepository.findByProductionJobOrderItemId(itemId)))
                .toList();
    }

    private Delivery lockPendingDelivery(Long deliveryId) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(ResourceNotFoundException::new);
        if (delivery.getStatus() != DeliveryStatus.ON_DELIVERING) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        return delivery;
    }

    private List<RxOrder> lockDeliveringOrders(Long deliveryId) {
        List<Long> orderIds = deliveryItemRepository.findOrderIdsByDeliveryId(deliveryId);
        if (orderIds.isEmpty()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        List<RxOrder> orders = new ArrayList<>(orderIds.size());
        for (Long orderId : orderIds) {
            RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                    .orElseThrow(ResourceNotFoundException::new);
            // UC-CS-03 precondition: the order is On Delivering. settleOrderStatus never leaves an order Fail Delivery
            // while one of its deliveries is still on the way.
            if (!OrderStatusCode.ON_DELIVERING.name().equals(order.getOrderStatus().getCode())) {
                throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
            }
            orders.add(order);
        }
        return orders;
    }

    private User requireConfirmer(Long confirmedByUserId) {
        if (confirmedByUserId == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        return userRepository.findById(confirmedByUserId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    private boolean invalidProofPhoto(MultipartFile file) {
        return file == null || file.isEmpty() || file.getSize() > MAX_PROOF_FILE_BYTES
                || file.getContentType() == null || !PROOF_IMAGE_TYPES.contains(file.getContentType());
    }

    private void saveProofPhotos(Delivery delivery, User confirmedBy, List<MultipartFile> files) {
        List<String> storedPaths = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    for (String path : storedPaths) {
                        try {
                            fileStorageService.delete(path);
                        } catch (AppException exception) {
                            log.warn("Could not remove rolled-back delivery photo: {}", path, exception);
                        }
                    }
                }
            }
        });

        for (MultipartFile file : files) {
            String path = fileStorageService.store(file, "delivery-proofs/" + delivery.getId());
            storedPaths.add(path);
            String name = StringUtils.getFilename(file.getOriginalFilename());
            if (!StringUtils.hasText(name) || name.length() > 255) {
                name = "delivery-proof";
            }

            attachmentRepository.save(Attachment.builder()
                    .delivery(delivery)
                    .uploadedBy(confirmedBy)
                    .fileUrl(path)
                    .fileName(name)
                    .mimeType(file.getContentType())
                    .fileSize((int) file.getSize())
                    .build());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Delivery> searchDeliveries(Specification<Delivery> spec, Pageable pageable) {
        return deliveryRepository.findAll(spec, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Delivery getDeliveryDetail(Long deliveryId) {
        return deliveryRepository.findWithDetailsById(deliveryId)
                .orElseThrow(ResourceNotFoundException::new);
    }
}
