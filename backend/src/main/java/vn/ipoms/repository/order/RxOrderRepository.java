package vn.ipoms.repository.order;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.order.RxOrder;

public interface RxOrderRepository extends JpaRepository<RxOrder, Long>, JpaSpecificationExecutor<RxOrder> {

    /**
     * Order list (UC-DE-04). Only to-one relations are fetched so paging stays in SQL;
     * items of the page are loaded separately by the service.
     */
    @Override
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus", "salesEmployee"})
    Page<RxOrder> findAll(Specification<RxOrder> spec, Pageable pageable);

    /** Detail, edit draft, submit: a not-deleted order with its header relations. */
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus", "salesEmployee"})
    Optional<RxOrder> findByIdAndDeletedFalse(Long id);

    /**
     * Open orders of a dealer (GBR-AC-03): submitted, not yet delivered, not held for credit
     * and not in one of the excluded statuses (Returned, Rejected, Cancelled).
     */
    @Query("""
            select coalesce(sum(o.totalAmount), 0) from RxOrder o
            where o.dealer.id = :dealerId
              and o.submittedAt is not null
              and o.deliveredDate is null
              and o.holdCredit = false
              and o.orderStatus.id not in :excludedStatusIds
            """)
    BigDecimal sumOpenOrders(@Param("dealerId") Long dealerId,
                             @Param("excludedStatusIds") Collection<Long> excludedStatusIds);

    /** Total of the dealer's delivered orders (debt starts at the first On Delivering date). */
    @Query("""
            select coalesce(sum(o.totalAmount), 0) from RxOrder o
            where o.dealer.id = :dealerId
              and o.deliveredDate is not null
            """)
    BigDecimal sumDeliveredOrders(@Param("dealerId") Long dealerId);
}
