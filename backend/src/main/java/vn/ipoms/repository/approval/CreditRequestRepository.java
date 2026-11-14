package vn.ipoms.repository.approval;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;

public interface CreditRequestRepository
        extends JpaRepository<CreditRequest, Long>, JpaSpecificationExecutor<CreditRequest> {

    /** Accountant / Director list, filtered by type / status / dealer; to-one relations only. */
    @Override
    @EntityGraph(attributePaths = {"dealer", "rxOrder", "requestedBy", "decidedBy"})
    Page<CreditRequest> findAll(Specification<CreditRequest> spec, Pageable pageable);

    /**
     * The PENDING RELEASE_HELD_ORDER of an order (at most one): avoids a duplicate on
     * re-submit and is closed when the order is cancelled or rejected.
     */
    Optional<CreditRequest> findFirstByRxOrderIdAndStatus(Long rxOrderId, ApprovalStatus status);

    /** Blocks a second PENDING RAISE_LIMIT for the same dealer. */
    boolean existsByDealerIdAndRequestTypeAndStatus(
            Long dealerId, CreditRequestType requestType, ApprovalStatus status);
}
