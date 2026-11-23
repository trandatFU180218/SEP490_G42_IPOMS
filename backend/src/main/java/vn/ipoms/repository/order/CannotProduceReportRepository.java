package vn.ipoms.repository.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.order.CannotProduceReport;

import java.util.List;
import java.util.Optional;

public interface CannotProduceReportRepository extends JpaRepository<CannotProduceReport, Long> {

    @EntityGraph(attributePaths = {"reasonCategory", "orderItem", "rxOrder"})
    List<CannotProduceReport> findByRxOrderId(Long rxOrderId);

    @EntityGraph(attributePaths = {"reasonCategory", "orderItem", "rxOrder"})
    Optional<CannotProduceReport> findFirstByRxOrderIdOrderByCreatedAtDesc(Long rxOrderId);

    @Query("""
            select distinct report.rxOrder.id
            from CannotProduceReport report
            where report.rxOrder.id in :orderIds
            """)
    List<Long> findReportedOrderIds(@Param("orderIds") List<Long> orderIds);
}
