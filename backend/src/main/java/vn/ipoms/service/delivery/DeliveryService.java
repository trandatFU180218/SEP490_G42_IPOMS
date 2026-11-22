package vn.ipoms.service.delivery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.entity.delivery.Delivery;

import java.time.Instant;
import java.util.List;

public interface DeliveryService {

    /**
     * Create delivery shipment for packaged order items (UC-CS-08).
     */
    Delivery createShipment(List<Long> orderItemIds, String deliveryMethod, String shipperName, String waybillNo, Long csUserId);

    /**
     * Update delivery result as SUCCESS or FAILED (UC-CS-03).
     * On SUCCESS: transitions order to DELIVERED and triggers warranty ticket auto-generation.
     */
    Delivery updateDeliveryResult(Long deliveryId, boolean success, String failReason, Long confirmedByUserId);

    Delivery recordSuccess(
            Long deliveryId,
            Instant deliveredAt,
            List<MultipartFile> files,
            Long confirmedByUserId);

    Delivery recordFailure(
            Long deliveryId,
            String reason,
            Long confirmedByUserId);

    /**
     * Paged search of deliveries with filters.
     */
    Page<Delivery> searchDeliveries(Specification<Delivery> spec, Pageable pageable);

    /**
     * Get shipment detail with items and proof attachments.
     */
    Delivery getDeliveryDetail(Long deliveryId);
}
