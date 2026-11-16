package vn.ipoms.repository.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.RecallRequest;

import java.util.List;
import java.util.Optional;

public interface RecallRequestRepository extends JpaRepository<RecallRequest, Long> {

    @EntityGraph(attributePaths = {"rxOrder", "requestedBy", "decidedBy"})
    List<RecallRequest> findByRxOrderIdOrderByRequestedAtDesc(Long rxOrderId);

    @EntityGraph(attributePaths = {"rxOrder", "requestedBy", "decidedBy"})
    Optional<RecallRequest> findByRxOrderIdAndStatus(Long rxOrderId, RecallRequestStatus status);

    @EntityGraph(attributePaths = {"rxOrder.dealer", "requestedBy"})
    Page<RecallRequest> findByStatus(RecallRequestStatus status, Pageable pageable);
}
