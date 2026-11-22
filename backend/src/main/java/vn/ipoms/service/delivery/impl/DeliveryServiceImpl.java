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
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.delivery.DeliveryItemId;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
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
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.delivery.DeliveryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.service.finance.PrepaymentAllocationService;
import vn.ipoms.util.DateTimeUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

    @Override
    @Transactional
    public Delivery createShipment(List<Long> orderItemIds, String deliveryMethod, String shipperName, String waybillNo, Long csUserId) {
        if (orderItemIds == null || orderItemIds.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "At least one order item is required for delivery");
        }

        String shipmentNo = codeGeneratorService.generateShipmentNo();

        Delivery delivery = Delivery.builder()
                .shipmentNo(shipmentNo)
                .deliveryMethod(deliveryMethod != null ? deliveryMethod : "COURIER")
                .shipperName(shipperName)
                .waybillNo(waybillNo)
                .status(DeliveryStatus.ON_DELIVERING)
                .createdBy(csUserId != null ? csUserId : 1L)
                .build();

        Delivery savedDelivery = deliveryRepository.save(delivery);

        Set<Long> processedOrders = new HashSet<>();
        for (Long itemId : orderItemIds) {
            OrderItem item = orderItemRepository.findById(itemId)
                    .orElseThrow(ResourceNotFoundException::new);

            DeliveryItem deliveryItem = DeliveryItem.builder()
                    .id(new DeliveryItemId(savedDelivery.getId(), itemId))
                    .delivery(savedDelivery)
                    .orderItem(item)
                    .pairQty(1)
                    .build();
            deliveryItemRepository.save(deliveryItem);

            Long orderId = item.getRxOrder().getId();
            if (processedOrders.add(orderId)) {
                prepaymentAllocationService.onFirstDelivery(orderId, LocalDateTime.now());
                orderStateMachineService.transition(orderId, OrderStatusCode.ON_DELIVERING, "Shipment dispatched: " + shipmentNo, csUserId);
            }
        }

        return savedDelivery;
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
            if (deliveryItemRepository.countItemsWithUndeliveredPairs(orderId, DeliveryStatus.SUCCESS) > 0) {
                continue;
            }

            orderStateMachineService.transition(
                    orderId, OrderStatusCode.SUCCESS_DELIVERY, "Shipment successfully delivered", confirmedByUserId);
            if (order.getWarrantyRequest() == null && !warrantyTicketRepository.existsByRxOrderId(orderId)) {
                warrantyTicketService.createWarrantyTicket(orderId, WarrantyTicketSource.AUTO, null);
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

        for (RxOrder order : orders) {
            orderStateMachineService.transition(
                    order.getId(), OrderStatusCode.FAIL_DELIVERY, failureReason, confirmedByUserId);
        }
        return deliveryRepository.save(delivery);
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
