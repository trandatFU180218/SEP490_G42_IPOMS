package vn.ipoms.repository.finance;

import java.math.BigDecimal;
import java.util.Optional;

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
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

public interface PaymentRequestRepository
        extends JpaRepository<PaymentRequest, Long>,
                JpaSpecificationExecutor<PaymentRequest>,
                PaymentRequestRepositoryCustom {

    @Override
    @EntityGraph(attributePaths = "dealer")
    Page<PaymentRequest> findAll(Specification<PaymentRequest> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"dealer", "decidedBy"})
    Optional<PaymentRequest> findOne(Specification<PaymentRequest> spec);

    /** Locks the request while its status is checked and evidence is saved. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentRequest p where p.id = :id")
    Optional<PaymentRequest> findByIdForUpdate(@Param("id") Long id);

    /**
     * Actual amount received of the dealer's payment requests in the given status (CONFIRMED).
     * Current debt = delivered orders − confirmed payments (GBR-AC-03): allocations move money
     * from confirmed payments to delivered orders, so the unallocated rest is the prepayment.
     */
    @Query("""
            select coalesce(sum(p.actualAmount), 0) from PaymentRequest p
            where p.dealer.id = :dealerId
              and p.status = :status
            """)
    BigDecimal sumActualAmount(@Param("dealerId") Long dealerId,
                               @Param("status") PaymentRequestStatus status);
}
