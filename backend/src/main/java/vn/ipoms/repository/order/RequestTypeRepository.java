package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.RequestType;

public interface RequestTypeRepository extends JpaRepository<RequestType, Long> {
}
