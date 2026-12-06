package vn.ipoms.repository.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.production.ProductionJob;

import java.util.List;
import java.util.Optional;

public interface ProductionJobRepository extends JpaRepository<ProductionJob, Long>, JpaSpecificationExecutor<ProductionJob> {

    @Query("SELECT j FROM ProductionJob j WHERE j.orderItem.rxOrder.id = :orderId")
    List<ProductionJob> findByRxOrderId(@Param("orderId") Long orderId);

    /** Newest job with this number, for a lookup when no job holding it is open any more. */
    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Optional<ProductionJob> findFirstByJobNoIgnoreCaseOrderByIdDesc(String jobNo);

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

    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    List<ProductionJob> findByOrderItemIdOrderByAttemptNoAsc(Long orderItemId);

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    Page<ProductionJob> findByStatus(ProductionJobStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"orderItem.rxOrder"})
    Page<ProductionJob> findByAttemptType(AttemptType attemptType, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Page<ProductionJob> findAll(Specification<ProductionJob> spec, Pageable pageable);
}
