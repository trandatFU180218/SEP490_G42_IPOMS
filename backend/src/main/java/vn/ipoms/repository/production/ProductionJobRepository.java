package vn.ipoms.repository.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductionJobRepository extends JpaRepository<ProductionJob, Long>, JpaSpecificationExecutor<ProductionJob> {

    @Query("SELECT j FROM ProductionJob j WHERE j.orderItem.rxOrder.id = :orderId")
    List<ProductionJob> findByRxOrderId(@Param("orderId") Long orderId);

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    @Query("select j from ProductionJob j where j.orderItem.rxOrder.id in :orderIds")
    List<ProductionJob> findByRxOrderIdIn(@Param("orderIds") Collection<Long> orderIds);

    /** Newest job with this number, for a lookup when no job holding it is open any more. */
    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Optional<ProductionJob> findFirstByJobNoIgnoreCaseOrderByIdDesc(String jobNo);

    @EntityGraph(attributePaths = {"orderItem.rxOrder.orderStatus", "orderItem.lensProduct"})
    List<ProductionJob> findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc(String jobNo);

    boolean existsByJobNoIgnoreCaseAndJobActiveTrue(String jobNo);

    /** The one open job holding this number; a warranty rework may reuse the number of a finished job. */
    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Optional<ProductionJob> findByJobNoIgnoreCaseAndJobActiveTrue(String jobNo);

    /**
     * Every job of an original order item and of the "-BH" orders made for it (warranty requests on
     * that item), newest first: the JOB to prefill and the jobs whose number a warranty rework may reuse.
     */
    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    @Query("""
            select j from ProductionJob j
            join j.orderItem item
            join item.rxOrder o
            left join o.warrantyRequest wr
            where item.id = :originalItemId
               or wr.orderItem.id = :originalItemId
            order by j.approvedAt desc, j.id desc
            """)
    List<ProductionJob> findLineageJobsByOriginalOrderItemId(@Param("originalItemId") Long originalItemId);

    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Optional<ProductionJob> findByOrderItemIdAndJobActiveTrue(Long orderItemId);

    List<ProductionJob> findByOrderItemIdInAndJobActiveTrue(Collection<Long> orderItemIds);

    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    List<ProductionJob> findByOrderItemIdOrderByAttemptNoAsc(Long orderItemId);

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    Page<ProductionJob> findByStatus(ProductionJobStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    Page<ProductionJob> findByAttemptType(AttemptType attemptType, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Page<ProductionJob> findAll(Specification<ProductionJob> spec, Pageable pageable);

    /** Latest attempt per jobNo filtered in DB (paged, used when no display-status filter is applied). */
    @EntityGraph(attributePaths = {"orderItem.rxOrder.orderStatus", "orderItem.lensProduct"})
    @Query(value = """
            select j from ProductionJob j
            join j.orderItem oi
            join oi.rxOrder o
            where j.jobNo is not null
              and not exists (
                  select j2.id from ProductionJob j2
                  where j2.jobNo = j.jobNo
                    and (
                        (j2.jobActive = true and j.jobActive = false)
                        or (j2.jobActive = j.jobActive and j2.attemptNo > j.attemptNo)
                        or (j2.jobActive = j.jobActive and j2.attemptNo = j.attemptNo and j2.id > j.id)
                    )
              )
              and (:orderId is null or o.id = :orderId)
              and (:keyword is null or lower(j.jobNo) like :keyword or lower(o.orderCode) like :keyword)
              and (:filterByIds = false or j.id in :resolvedIds)
            order by j.id desc
            """,
            countQuery = """
            select count(j) from ProductionJob j
            join j.orderItem oi
            join oi.rxOrder o
            where j.jobNo is not null
              and not exists (
                  select j2.id from ProductionJob j2
                  where j2.jobNo = j.jobNo
                    and (
                        (j2.jobActive = true and j.jobActive = false)
                        or (j2.jobActive = j.jobActive and j2.attemptNo > j.attemptNo)
                        or (j2.jobActive = j.jobActive and j2.attemptNo = j.attemptNo and j2.id > j.id)
                    )
              )
              and (:orderId is null or o.id = :orderId)
              and (:keyword is null or lower(j.jobNo) like :keyword or lower(o.orderCode) like :keyword)
              and (:filterByIds = false or j.id in :resolvedIds)
            """)
    Page<ProductionJob> searchLatestJobs(
            @Param("orderId") Long orderId,
            @Param("keyword") String keyword,
            @Param("filterByIds") boolean filterByIds,
            @Param("resolvedIds") Collection<Long> resolvedIds,
            Pageable pageable);

    /** Same DB-filtered latest-per-jobNo query without paging, used when filtering by derived display status. */
    @EntityGraph(attributePaths = {"orderItem.rxOrder.orderStatus", "orderItem.lensProduct"})
    @Query("""
            select j from ProductionJob j
            join j.orderItem oi
            join oi.rxOrder o
            where j.jobNo is not null
              and not exists (
                  select j2.id from ProductionJob j2
                  where j2.jobNo = j.jobNo
                    and (
                        (j2.jobActive = true and j.jobActive = false)
                        or (j2.jobActive = j.jobActive and j2.attemptNo > j.attemptNo)
                        or (j2.jobActive = j.jobActive and j2.attemptNo = j.attemptNo and j2.id > j.id)
                    )
              )
              and (:orderId is null or o.id = :orderId)
              and (:keyword is null or lower(j.jobNo) like :keyword or lower(o.orderCode) like :keyword)
              and (:filterByIds = false or j.id in :resolvedIds)
            order by j.id desc
            """)
    List<ProductionJob> findLatestJobs(
            @Param("orderId") Long orderId,
            @Param("keyword") String keyword,
            @Param("filterByIds") boolean filterByIds,
            @Param("resolvedIds") Collection<Long> resolvedIds);

    // -------------------------------------------------------------------------
    // Lab order queue & packing queue JPQL queries (kept in production repo)
    // -------------------------------------------------------------------------

    @Query(value = """
            select o from RxOrder o
            left join fetch o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            order by case when coalesce(o.expectedDate, o.requestedDate) is null then 1 else 0 end asc,
                     coalesce(o.expectedDate, o.requestedDate) asc,
                     o.id desc
            """,
            countQuery = """
            select count(o) from RxOrder o
            join o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            """)
    Page<RxOrder> searchLabOrdersDueAsc(
            @Param("statuses") Collection<String> statuses,
            @Param("onHold") Boolean onHold,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query(value = """
            select o from RxOrder o
            left join fetch o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            order by case when coalesce(o.expectedDate, o.requestedDate) is null then 1 else 0 end asc,
                     coalesce(o.expectedDate, o.requestedDate) desc,
                     o.id desc
            """,
            countQuery = """
            select count(o) from RxOrder o
            join o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            """)
    Page<RxOrder> searchLabOrdersDueDesc(
            @Param("statuses") Collection<String> statuses,
            @Param("onHold") Boolean onHold,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query(value = """
            select o from RxOrder o
            left join fetch o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            order by case when (select max(h.changedAt) from OrderStatusHistory h
                                where h.rxOrder.id = o.id and upper(h.toStatus.code) = 'CANCELLED') is null
                          then 1 else 0 end asc,
                     (select max(h.changedAt) from OrderStatusHistory h
                      where h.rxOrder.id = o.id and upper(h.toStatus.code) = 'CANCELLED') desc,
                     o.id desc
            """,
            countQuery = """
            select count(o) from RxOrder o
            join o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            """)
    Page<RxOrder> searchLabOrdersCancelledDesc(
            @Param("statuses") Collection<String> statuses,
            @Param("onHold") Boolean onHold,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query(value = """
            select o from RxOrder o
            left join fetch o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            order by case when (select max(h.changedAt) from OrderStatusHistory h
                                where h.rxOrder.id = o.id and upper(h.toStatus.code) = 'CANCELLED') is null
                          then 1 else 0 end asc,
                     (select max(h.changedAt) from OrderStatusHistory h
                      where h.rxOrder.id = o.id and upper(h.toStatus.code) = 'CANCELLED') asc,
                     o.id desc
            """,
            countQuery = """
            select count(o) from RxOrder o
            join o.orderStatus s
            where o.deleted = false
              and upper(s.code) in :statuses
              and (:onHold is null
                   or (:onHold = true and (o.holdCredit = true or o.holdDiscount = true))
                   or (:onHold = false and o.holdCredit = false and o.holdDiscount = false))
              and (:keyword is null or lower(o.orderCode) like :keyword)
            """)
    Page<RxOrder> searchLabOrdersCancelledAsc(
            @Param("statuses") Collection<String> statuses,
            @Param("onHold") Boolean onHold,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query(value = """
            select o from RxOrder o
            left join fetch o.orderStatus s
            where o.deleted = false
              and upper(s.code) = 'IN_PROCESS'
              and (:keyword is null
                   or lower(o.orderCode) like :keyword
                   or exists (
                       select 1 from ProductionJob j
                       where j.orderItem.rxOrder.id = o.id
                         and lower(j.jobNo) like :keyword
                   ))
            order by case when coalesce(o.expectedDate, o.requestedDate) is null then 1 else 0 end asc,
                     coalesce(o.expectedDate, o.requestedDate) asc,
                     o.id desc
            """,
            countQuery = """
            select count(o) from RxOrder o
            join o.orderStatus s
            where o.deleted = false
              and upper(s.code) = 'IN_PROCESS'
              and (:keyword is null
                   or lower(o.orderCode) like :keyword
                   or exists (
                       select 1 from ProductionJob j
                       where j.orderItem.rxOrder.id = o.id
                         and lower(j.jobNo) like :keyword
                   ))
            """)
    Page<RxOrder> searchPackingOrders(@Param("keyword") String keyword, Pageable pageable);

    @Query("select oi.rxOrder.id, count(oi) from OrderItem oi where oi.rxOrder.id in :orderIds group by oi.rxOrder.id")
    List<Object[]> countOrderItemsByRxOrderIdIn(@Param("orderIds") Collection<Long> orderIds);

    @Query("select cp from CannotProduceReport cp left join fetch cp.reasonCategory where cp.rxOrder.id in :orderIds order by cp.id asc")
    List<CannotProduceReport> findCannotProduceByRxOrderIdIn(@Param("orderIds") Collection<Long> orderIds);

    @Query("select r from RecallRequest r where r.rxOrder.id in :orderIds order by r.requestedAt desc")
    List<RecallRequest> findRecallsByRxOrderIdIn(@Param("orderIds") Collection<Long> orderIds);

    @Query("""
            select h from OrderStatusHistory h
            left join fetch h.fromStatus
            left join fetch h.toStatus
            left join fetch h.changedBy
            where h.rxOrder.id in :orderIds
            order by h.changedAt desc, h.id desc
            """)
    List<OrderStatusHistory> findStatusHistoriesByRxOrderIdIn(@Param("orderIds") Collection<Long> orderIds);

    @Query("select e from Employee e join fetch e.user where e.user.id in :userIds")
    List<Employee> findEmployeesByUserIdIn(@Param("userIds") Collection<Long> userIds);

    @Query("select u from User u where u.id in :userIds")
    List<User> findUsersByIdIn(@Param("userIds") Collection<Long> userIds);
}
