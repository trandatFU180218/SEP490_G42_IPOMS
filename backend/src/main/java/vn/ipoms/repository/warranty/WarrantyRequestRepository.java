package vn.ipoms.repository.warranty;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WarrantyRequestRepository extends JpaRepository<WarrantyRequest, Long>, JpaSpecificationExecutor<WarrantyRequest> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from WarrantyRequest request where request.id = :id")
    Optional<WarrantyRequest> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"orderItem.rxOrder.dealer", "defectGroup", "requestedBy", "qcBy", "receivedBy", "releasedBy"})
    Optional<WarrantyRequest> findByRequestCode(String requestCode);

    @EntityGraph(attributePaths = {"orderItem.rxOrder.dealer", "orderItem.rxOrder.branch", "orderItem.eyes", "orderItem.lensProduct.coating", "defectGroup", "requestedBy", "qcBy", "receivedBy", "releasedBy"})
    Optional<WarrantyRequest> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"orderItem.rxOrder", "defectGroup"})
    List<WarrantyRequest> findByOrderItemId(Long orderItemId);

    /**
     * Requests of these order items that count for the repeat-claim warning (GBR-CS-02): every request
     * except the ones the sender cancelled. Used to work out repeatClaim for a whole page in one query.
     */
    @Query("""
            select wr
            from WarrantyRequest wr
            where wr.orderItem.id in :itemIds
              and wr.requestStatus <> vn.ipoms.entity.enums.WarrantyRequestStatus.CANCELLED
            """)
    List<WarrantyRequest> findNonCancelledByOrderItemIds(@Param("itemIds") Collection<Long> itemIds);

    Optional<WarrantyRequest> findFirstByOrderItemIdAndRequestStatusAndEyeInOrderByIdAsc(
            Long orderItemId,
            WarrantyRequestStatus requestStatus,
            Collection<WarrantyEye> eyes);

    @EntityGraph(attributePaths = {"orderItem.rxOrder.dealer", "defectGroup"})
    Page<WarrantyRequest> findByRequestStatus(WarrantyRequestStatus requestStatus, Pageable pageable);

    @EntityGraph(attributePaths = {"orderItem.rxOrder.dealer", "defectGroup"})
    Page<WarrantyRequest> findByProcessingStatus(WarrantyProcessingStatus processingStatus, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"orderItem.rxOrder.dealer", "defectGroup", "requestedBy"})
    Page<WarrantyRequest> findAll(Specification<WarrantyRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"orderItem.lensProduct", "defectGroup", "requestedBy"})
    List<WarrantyRequest> findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(Long orderId);

    boolean existsByOrderItemRxOrderId(Long orderId);

    interface TicketRequestCounts {
        Long getOrderId();
        Long getNewRequestCount();
        Long getOngoingRequestCount();
    }

    @Query("""
            select wr.orderItem.rxOrder.id as orderId,
                   sum(case when wr.requestStatus = :submitted then 1 else 0 end)
                       as newRequestCount,
                   sum(case when wr.requestStatus = :accepted
                                 and wr.processingStatus <> :closed then 1 else 0 end)
                       as ongoingRequestCount
            from WarrantyRequest wr
            where wr.orderItem.rxOrder.id in :orderIds
            group by wr.orderItem.rxOrder.id
            """)
    List<TicketRequestCounts> countRequestsByOrderIds(
            @Param("orderIds") Collection<Long> orderIds,
            @Param("submitted") WarrantyRequestStatus submitted,
            @Param("accepted") WarrantyRequestStatus accepted,
            @Param("closed") WarrantyProcessingStatus closed);

    @Query("""
            select wr.requestCode
            from WarrantyRequest wr
            where wr.orderItem.id = :itemId
              and wr.id <> :requestId
              and wr.eye in :eyes
              and (
                  wr.requestStatus = vn.ipoms.entity.enums.WarrantyRequestStatus.SUBMITTED
                  or (
                      wr.requestStatus = vn.ipoms.entity.enums.WarrantyRequestStatus.ACCEPTED
                      and wr.processingStatus not in (
                          vn.ipoms.entity.enums.WarrantyProcessingStatus.REJECTED,
                          vn.ipoms.entity.enums.WarrantyProcessingStatus.CLOSED
                      )
                  )
              )
            order by wr.id
            """)
    List<String> findOverlappingOpenRequestCodes(
            @Param("itemId") Long itemId,
            @Param("requestId") Long requestId,
            @Param("eyes") Collection<WarrantyEye> eyes,
            Pageable pageable);
}
