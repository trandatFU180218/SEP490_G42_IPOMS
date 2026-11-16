package vn.ipoms.repository.delivery;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.delivery.DeliveryItemId;

import java.util.List;

public interface DeliveryItemRepository extends JpaRepository<DeliveryItem, DeliveryItemId> {

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    List<DeliveryItem> findByIdDeliveryId(Long deliveryId);

    @EntityGraph(attributePaths = {"delivery"})
    List<DeliveryItem> findByIdOrderItemId(Long orderItemId);
}
