package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.order.OrderItemServiceId;

import java.util.List;

public interface OrderItemServiceRepository extends JpaRepository<OrderItemService, OrderItemServiceId> {

    @EntityGraph(attributePaths = {"additionalService"})
    List<OrderItemService> findByIdOrderItemId(Long orderItemId);
}
