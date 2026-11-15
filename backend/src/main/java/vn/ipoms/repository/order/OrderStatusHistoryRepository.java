package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatusHistory;

/** Status changes of an order; one row is written on every status action (submit, approve...). */
public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {
}
