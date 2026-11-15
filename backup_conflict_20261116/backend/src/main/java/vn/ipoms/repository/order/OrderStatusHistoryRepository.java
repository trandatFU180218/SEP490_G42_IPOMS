package vn.ipoms.repository.order;

<<<<<<< HEAD
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatusHistory;

import java.util.List;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {

    @EntityGraph(attributePaths = {"fromStatus", "toStatus", "changedBy"})
    List<OrderStatusHistory> findByRxOrderIdOrderByChangedAtAsc(Long rxOrderId);

    @EntityGraph(attributePaths = {"fromStatus", "toStatus", "changedBy"})
    List<OrderStatusHistory> findByRxOrderIdOrderByChangedAtDesc(Long rxOrderId);
=======
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatusHistory;

/** Status changes of an order; one row is written on every status action (submit, approve...). */
public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {
>>>>>>> develop
}
