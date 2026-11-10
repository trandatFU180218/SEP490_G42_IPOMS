package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.PriorityOrder;

public interface PriorityOrderRepository extends JpaRepository<PriorityOrder, Long> {
}
