package vn.ipoms.service.delivery;

import vn.ipoms.dto.request.delivery.CreateShipmentRequest;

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
    /**
     * UC-CS-08: records a delivery of pairs of one order (Ready to Delivery, On Delivering or Fail Delivery).
     * Each line ships 1..remaining pairs; remaining = quantity minus the pairs in deliveries still on the way or
     * delivered (failed deliveries do not count). A null pair count ships all remaining pairs of the line.
     */
    Delivery createShipment(List<CreateShipmentRequest.Item> lines, String deliveryMethod, String shipperName,
            String waybillNo, Long csUserId);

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
