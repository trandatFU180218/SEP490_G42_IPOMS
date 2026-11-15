package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderStatus;

<<<<<<< HEAD
import java.util.Optional;

public interface OrderStatusRepository extends JpaRepository<OrderStatus, Long> {

    Optional<OrderStatus> findByCode(String code);
=======
/**
 * Fixed order_status lookup. Services take a row by OrderStatusCode.X.getId(), never by its
 * display name.
 */
public interface OrderStatusRepository extends JpaRepository<OrderStatus, Long> {
>>>>>>> develop
}
