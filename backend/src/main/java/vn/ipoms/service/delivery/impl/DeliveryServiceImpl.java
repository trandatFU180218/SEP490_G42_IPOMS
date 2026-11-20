package vn.ipoms.service.delivery.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.delivery.DeliveryItemId;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.delivery.DeliveryRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.delivery.DeliveryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.service.finance.PrepaymentAllocationService;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DeliveryServiceImpl implements DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final OrderStateMachineService orderStateMachineService;
    private final WarrantyTicketService warrantyTicketService;
    private final PrepaymentAllocationService prepaymentAllocationService;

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
    @Transactional
    public Delivery updateDeliveryResult(Long deliveryId, boolean success, String failReason, Long confirmedByUserId) {
        Delivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(ResourceNotFoundException::new);

        if (delivery.getStatus() != DeliveryStatus.ON_DELIVERING) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Delivery shipment is not currently on delivering");
        }

        User confirmedBy = (confirmedByUserId != null) ? userRepository.findById(confirmedByUserId).orElse(null) : null;
        delivery.setConfirmedBy(confirmedBy);

        List<DeliveryItem> items = deliveryItemRepository.findByIdDeliveryId(deliveryId);
        Set<Long> affectedOrders = new HashSet<>();
        for (DeliveryItem di : items) {
            affectedOrders.add(di.getOrderItem().getRxOrder().getId());
        }

        if (success) {
            delivery.setStatus(DeliveryStatus.SUCCESS);
            delivery.setDeliveredAt(LocalDateTime.now());

            for (Long orderId : affectedOrders) {
                orderStateMachineService.transition(orderId, OrderStatusCode.SUCCESS_DELIVERY, "Shipment successfully delivered", confirmedByUserId);
                // Auto create warranty ticket for delivered order
                warrantyTicketService.createWarrantyTicket(orderId, WarrantyTicketSource.AUTO, confirmedByUserId);
            }
        } else {
            if (failReason == null || failReason.isBlank()) {
                throw new AppException(ErrorCode.BAD_REQUEST, "Fail reason is required for failed delivery");
            }
            delivery.setStatus(DeliveryStatus.FAILED);
            delivery.setFailReason(failReason);

            for (Long orderId : affectedOrders) {
                orderStateMachineService.transition(orderId, OrderStatusCode.FAIL_DELIVERY, "Delivery failed: " + failReason, confirmedByUserId);
            }
        }

        return deliveryRepository.save(delivery);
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
