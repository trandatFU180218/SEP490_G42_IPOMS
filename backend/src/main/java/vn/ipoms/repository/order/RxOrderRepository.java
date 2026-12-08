package vn.ipoms.repository.order;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.order.RxOrder;

public interface RxOrderRepository extends JpaRepository<RxOrder, Long>, JpaSpecificationExecutor<RxOrder> {

    /** Submitted, non-deleted RX orders grouped by status for a branch. */
    @Query("""
            select s.code as status,
                   count(o) as orderCount,
                   sum(case when s.id = :returnedStatusId then 0 else o.retailTotal end) as retailTotal
            from RxOrder o
            join o.orderStatus s
            where o.dealer.id = :dealerId
              and o.branch.id = :branchId
              and o.submittedAt is not null
              and o.deleted = false
            group by s.id, s.code
            order by s.id
            """)
    List<BranchOrderStatusAggregate> summarizeSubmittedBranchOrders(
            @Param("dealerId") Long dealerId,
            @Param("branchId") Long branchId,
            @Param("returnedStatusId") Long returnedStatusId);

    interface BranchOrderStatusAggregate {

        String getStatus();

        long getOrderCount();

        BigDecimal getRetailTotal();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from RxOrder o join fetch o.dealer where o.id = :id")
    Optional<RxOrder> findByIdForFinanceUpdate(@Param("id") Long id);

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

    /** Locks a non-deleted order while a recall request is checked and created. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from RxOrder o where o.id = :id and o.deleted = false")
    Optional<RxOrder> findByIdAndDeletedFalseForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o
            from RxOrder o
            where o.warrantyRequest.id = :requestId
              and o.deleted = false
            order by o.id
            """)
    List<RxOrder> findByWarrantyRequestIdForUpdate(@Param("requestId") Long requestId);

    Optional<RxOrder> findFirstByWarrantyRequestIdAndDeletedFalseOrderByIdDesc(Long warrantyRequestId);

    /** Warranty orders of a whole page of requests in one query; oldest first, so the newest wins when mapped. */
    List<RxOrder> findByWarrantyRequestIdInAndDeletedFalseOrderByIdAsc(Collection<Long> warrantyRequestIds);

    @Query("""
            select bh.orderCode
            from RxOrder bh
            join bh.warrantyRequest wr
            join wr.orderItem originalItem
            where originalItem.rxOrder.id = :originalOrderId
            """)
    List<String> findWarrantyOrderCodesByOriginalOrderId(
            @Param("originalOrderId") Long originalOrderId);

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

    /** Delivered and open order totals before subtracting confirmed payments. */
    @Query("""
            select o.dealer.id as dealerId, sum(o.totalAmount) as orderTotal
            from RxOrder o
            where o.dealer.id in :dealerIds
              and (
                  o.deliveredDate is not null
                  or (
                      o.submittedAt is not null
                      and o.deliveredDate is null
                      and o.holdCredit = false
                      and o.orderStatus.id not in :excludedStatusIds
                  )
              )
            group by o.dealer.id
            """)
    List<DealerCreditOrderTotal> sumCreditOrderTotalsByDealerIds(
            @Param("dealerIds") Collection<Long> dealerIds,
            @Param("excludedStatusIds") Collection<Long> excludedStatusIds);

    interface DealerCreditOrderTotal {

        Long getDealerId();

        BigDecimal getOrderTotal();
    }

    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus"})
    List<RxOrder> findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(Long dealerId);

    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus"})
    List<RxOrder> findByDealerIdInAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(
            Collection<Long> dealerIds);

    @Query("""
            select o from RxOrder o
            where o.dealer.id = :dealerId
              and o.submittedAt is not null
              and o.deliveredDate is null
              and o.orderStatus.id not in :excludedStatusIds
            order by o.submittedAt asc, o.id asc
            """)
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus"})
    List<RxOrder> findOpenOrdersForCredit(
            @Param("dealerId") Long dealerId,
            @Param("excludedStatusIds") Collection<Long> excludedStatusIds);

    @Query("""
            select o from RxOrder o
            where o.dealer.id in :dealerIds
              and o.submittedAt is not null
              and o.deliveredDate is null
              and o.orderStatus.id not in :excludedStatusIds
            order by o.submittedAt asc, o.id asc
            """)
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus"})
    List<RxOrder> findOpenOrdersForCreditIn(
            @Param("dealerIds") Collection<Long> dealerIds,
            @Param("excludedStatusIds") Collection<Long> excludedStatusIds);

    /**
     * Orders of a dealer held On Hold - Credit, oldest submission first (GBR-AC-16 release order).
     * The caller serialises the release by locking the dealer row first.
     */
    @EntityGraph(attributePaths = {"orderStatus"})
    List<RxOrder> findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(
            Long dealerId);
}
