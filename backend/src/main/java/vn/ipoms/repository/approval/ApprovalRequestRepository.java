package vn.ipoms.repository.approval;

import java.util.Optional;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;

public interface ApprovalRequestRepository
        extends JpaRepository<ApprovalRequest, Long>, JpaSpecificationExecutor<ApprovalRequest> {

    /** Director's approval list, filtered by type / status / dealer; to-one relations only. */
    @Override
    @EntityGraph(attributePaths = {"dealer", "rxOrder", "warrantyRequest", "requestedBy", "decidedBy"})
    Page<ApprovalRequest> findAll(Specification<ApprovalRequest> spec, Pageable pageable);

    /**
     * The open request of an order for one type, e.g. the PENDING ORDER_DISCOUNT: avoids a
     * duplicate on re-submit and is closed when the order is cancelled.
     */
    Optional<ApprovalRequest> findFirstByRxOrderIdAndRequestTypeAndStatus(
            Long rxOrderId, ApprovalRequestType requestType, ApprovalStatus status);

    boolean existsByDealerIdAndRequestTypeAndStatus(
            Long dealerId, ApprovalRequestType requestType, ApprovalStatus status);

    List<ApprovalRequest> findByRxOrderIdAndStatus(Long rxOrderId, ApprovalStatus status);
}
