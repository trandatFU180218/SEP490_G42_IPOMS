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

    @EntityGraph(attributePaths = {"orderItem.rxOrder", "approvedBy"})
    Optional<ProductionJob> findByJobNo(String jobNo);

    boolean existsByJobNoIgnoreCaseAndJobActiveTrue(String jobNo);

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
