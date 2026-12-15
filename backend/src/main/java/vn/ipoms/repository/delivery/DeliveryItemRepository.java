package vn.ipoms.repository.delivery;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.delivery.DeliveryItemId;
import vn.ipoms.entity.enums.DeliveryStatus;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeliveryItemRepository extends JpaRepository<DeliveryItem, DeliveryItemId> {

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    List<DeliveryItem> findByIdDeliveryId(Long deliveryId);

    @EntityGraph(attributePaths = {"delivery"})
    List<DeliveryItem> findByIdOrderItemId(Long orderItemId);

    /** Lines of the order whose quantity exceeds the pairs in successful deliveries (cancelled lines are filtered by the caller). */
    @Query("""
            select oi.id
            from OrderItem oi
            where oi.rxOrder.id = :orderId
              and oi.quantity > (
                  select coalesce(sum(di.pairQty), 0)
                  from DeliveryItem di
                  where di.orderItem = oi
                    and di.delivery.status = :successfulStatus
              )
            order by oi.id
            """)
    List<Long> findItemIdsWithUndeliveredPairs(
            @Param("orderId") Long orderId,
            @Param("successfulStatus") DeliveryStatus successfulStatus);

    /** Deliveries of the order in the given status (UC-CS-03: is another delivery still on the way?). */
    @Query("""
            select count(distinct di.delivery.id)
            from DeliveryItem di
            where di.orderItem.rxOrder.id = :orderId
              and di.delivery.status = :status
            """)
    long countDeliveriesByOrderIdAndStatus(
            @Param("orderId") Long orderId,
            @Param("status") DeliveryStatus status);

    /** Is any of these order lines in a delivery with the given status? */
    boolean existsByOrderItemIdInAndDeliveryStatus(Collection<Long> orderItemIds, DeliveryStatus status);

    /** Pairs of an order line already in deliveries with one of the given statuses (UC-CS-08 remaining pairs). */
    @Query("""
            select coalesce(sum(di.pairQty), 0)
            from DeliveryItem di
            where di.orderItem.id = :orderItemId
              and di.delivery.status in :statuses
            """)
    long sumPairQtyByOrderItemIdAndDeliveryStatusIn(
            @Param("orderItemId") Long orderItemId,
            @Param("statuses") Collection<DeliveryStatus> statuses);

    @Query("""
            select distinct di.orderItem.rxOrder.id
            from DeliveryItem di
            where di.id.deliveryId = :deliveryId
            order by di.orderItem.rxOrder.id
            """)
    List<Long> findOrderIdsByDeliveryId(@Param("deliveryId") Long deliveryId);

    @Query("""
            select max(di.delivery.deliveredAt)
            from DeliveryItem di
            where di.orderItem.rxOrder.id = :orderId
              and di.delivery.status = :successfulStatus
            """)
    Optional<LocalDateTime> findLatestSuccessfulDeliveryAt(
            @Param("orderId") Long orderId,
            @Param("successfulStatus") DeliveryStatus successfulStatus);

    interface LatestDeliveryDate {
        Long getOrderId();
        LocalDateTime getDeliveredAt();
    }

    @Query("""
            select di.orderItem.rxOrder.id as orderId,
                   max(di.delivery.deliveredAt) as deliveredAt
            from DeliveryItem di
            where di.orderItem.rxOrder.id in :orderIds
              and di.delivery.status = :successfulStatus
            group by di.orderItem.rxOrder.id
            """)
    List<LatestDeliveryDate> findLatestSuccessfulDeliveryDates(
            @Param("orderIds") Collection<Long> orderIds,
            @Param("successfulStatus") DeliveryStatus successfulStatus);

    @EntityGraph(attributePaths = {"delivery", "delivery.confirmedBy"})
    List<DeliveryItem> findByOrderItemRxOrderId(Long orderId);
}
