package vn.ipoms.repository.finance;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

public interface PaymentRequestRepository
        extends JpaRepository<PaymentRequest, Long>, JpaSpecificationExecutor<PaymentRequest> {

    @Override
    @EntityGraph(attributePaths = {"dealer", "evidenceSubmittedBy", "decidedBy"})
    Page<PaymentRequest> findAll(Specification<PaymentRequest> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"dealer", "evidenceSubmittedBy", "decidedBy"})
    Optional<PaymentRequest> findById(Long id);

    /** Locks a payment request while its evidence submission is processed. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentRequest p where p.id = :id")
    Optional<PaymentRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("select p.dealer.id from PaymentRequest p where p.id = :id")
    Optional<Long> findDealerIdByRequestId(@Param("id") Long id);

    boolean existsByBankRefIgnoreCaseAndStatusAndIdNot(
            String bankRef, PaymentRequestStatus status, Long id);

    @EntityGraph(attributePaths = {"dealer", "decidedBy"})
    List<PaymentRequest> findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(
            Long dealerId, PaymentRequestStatus status);

    @EntityGraph(attributePaths = "dealer")
    List<PaymentRequest> findByDealerIdInAndStatusOrderByReceivedDateAscIdAsc(
            Collection<Long> dealerIds, PaymentRequestStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select p from PaymentRequest p
            where p.dealer.id = :dealerId and p.status = vn.ipoms.entity.enums.PaymentRequestStatus.CONFIRMED
            order by p.receivedDate asc, p.id asc
            """)
    List<PaymentRequest> findConfirmedForAllocation(@Param("dealerId") Long dealerId);

    @Query("""
            select coalesce(sum(p.requestAmount), 0) from PaymentRequest p
            where p.dealer.id = :dealerId and p.status in :statuses
            """)
    BigDecimal sumRequestedAmount(@Param("dealerId") Long dealerId,
                                  @Param("statuses") Collection<PaymentRequestStatus> statuses);

    @Query("""
            select p.dealer.id as dealerId, sum(p.requestAmount) as amount
            from PaymentRequest p
            where p.dealer.id in :dealerIds and p.status in :statuses
            group by p.dealer.id
            """)
    List<DealerRequestedAmount> sumRequestedAmountByDealerIds(
            @Param("dealerIds") Collection<Long> dealerIds,
            @Param("statuses") Collection<PaymentRequestStatus> statuses);

    interface DealerRequestedAmount {
        Long getDealerId();
        BigDecimal getAmount();
    }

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
