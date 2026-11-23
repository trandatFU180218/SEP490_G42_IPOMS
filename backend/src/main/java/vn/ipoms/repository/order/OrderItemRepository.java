package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.OrderItem;

import java.util.List;
import java.util.Optional;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @EntityGraph(attributePaths = {"lensProduct", "eyes"})
    List<OrderItem> findByRxOrderIdOrderByLineNoAsc(Long rxOrderId);

    @EntityGraph(attributePaths = {"lensProduct"})
    List<OrderItem> findByRxOrderIdIn(List<Long> orderIds);

    @EntityGraph(attributePaths = {"lensProduct", "eyes", "rxOrder"})
    Optional<OrderItem> findWithDetailsById(Long id);
}
