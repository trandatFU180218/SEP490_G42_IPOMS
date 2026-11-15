package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatus;

import java.util.Optional;

public interface OrderStatusRepository extends JpaRepository<OrderStatus, Long> {

    Optional<OrderStatus> findByCode(String code);
}
