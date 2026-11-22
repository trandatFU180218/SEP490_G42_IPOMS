package vn.ipoms.repository.delivery;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.enums.DeliveryStatus;

import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long>, JpaSpecificationExecutor<Delivery> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d where d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"items.orderItem.rxOrder", "createdBy", "confirmedBy"})
    Optional<Delivery> findByShipmentNo(String shipmentNo);

    @EntityGraph(attributePaths = {"items.orderItem.rxOrder", "createdBy", "confirmedBy"})
    Optional<Delivery> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"createdBy", "confirmedBy"})
    Page<Delivery> findByStatus(DeliveryStatus status, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"createdBy", "confirmedBy"})
    Page<Delivery> findAll(Specification<Delivery> spec, Pageable pageable);
}
