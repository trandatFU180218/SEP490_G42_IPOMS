package vn.ipoms.repository.finance;

import java.math.BigDecimal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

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
