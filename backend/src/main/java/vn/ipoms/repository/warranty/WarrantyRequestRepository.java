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
}
