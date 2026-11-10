package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.Request;

public interface RequestRepository extends JpaRepository<Request, Long> {
}
