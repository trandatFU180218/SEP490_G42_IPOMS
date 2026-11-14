package vn.ipoms.repository.order;

import java.util.Optional;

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
     * items of the page are loaded separately by the service.
     */
    @Override
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus", "salesEmployee"})
    Page<RxOrder> findAll(Specification<RxOrder> spec, Pageable pageable);

    /** Detail, edit draft, submit: a not-deleted order with its header relations. */
    @EntityGraph(attributePaths = {"dealer", "branch", "orderStatus", "salesEmployee"})
    Optional<RxOrder> findByIdAndDeletedFalse(Long id);
}
