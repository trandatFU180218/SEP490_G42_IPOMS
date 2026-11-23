package vn.ipoms.repository.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.RecallRequest;

import java.util.List;
import java.util.Optional;

public interface RecallRequestRepository extends JpaRepository<RecallRequest, Long> {

    @Query("select r.rxOrder.id from RecallRequest r where r.id = :requestId")
    Optional<Long> findOrderIdByRequestId(@Param("requestId") Long requestId);

    @EntityGraph(attributePaths = {"rxOrder", "requestedBy", "decidedBy"})
    List<RecallRequest> findByRxOrderIdOrderByRequestedAtDesc(Long rxOrderId);

    @EntityGraph(attributePaths = {"rxOrder", "requestedBy", "decidedBy"})
    Optional<RecallRequest> findByRxOrderIdAndStatus(Long rxOrderId, RecallRequestStatus status);

    @EntityGraph(attributePaths = {"rxOrder.dealer", "requestedBy"})
    Page<RecallRequest> findByStatus(RecallRequestStatus status, Pageable pageable);

    @Query("""
            select distinct r.rxOrder.id
            from RecallRequest r
            where r.rxOrder.id in :orderIds
              and r.status = :status
            """)
    List<Long> findOrderIdsByStatus(
            @Param("orderIds") List<Long> orderIds,
            @Param("status") RecallRequestStatus status);
}
