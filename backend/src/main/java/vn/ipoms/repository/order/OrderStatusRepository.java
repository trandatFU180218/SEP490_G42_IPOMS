package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatus;

public interface OrderStatusRepository extends JpaRepository<OrderStatus, Long> {
}
