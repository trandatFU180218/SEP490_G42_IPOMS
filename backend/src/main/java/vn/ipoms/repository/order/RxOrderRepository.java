package vn.ipoms.repository.order;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.order.RxOrder;

public interface RxOrderRepository extends JpaRepository<RxOrder, Long>, JpaSpecificationExecutor<RxOrder> {

    /**
     * Order list (UC-DE-04). Only to-one relations are fetched so paging stays in SQL;
     * items/lens of the page are loaded separately by the service.
     */
    @Override
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus", "employee"})
    Page<RxOrder> findAll(Specification<RxOrder> spec, Pageable pageable);

    /** Orders of a dealer already submitted in a period; the base of the monthly code sequence. */
    long countByDealerIdAndSubmittedAtGreaterThanEqualAndSubmittedAtLessThan(
            Long dealerId, LocalDateTime from, LocalDateTime to);
}
