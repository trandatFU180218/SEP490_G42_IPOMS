package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.order.RequestStatus;

public interface RequestStatusRepository extends JpaRepository<RequestStatus, Long> {
}
