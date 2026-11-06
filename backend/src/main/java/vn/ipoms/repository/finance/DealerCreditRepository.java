package vn.ipoms.repository.finance;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.finance.DealerCredit;

public interface DealerCreditRepository extends JpaRepository<DealerCredit, Long> {

    /**
     * Locks the dealer's credit row until the transaction ends, so two orders submitted at the
     * same time cannot both pass the limit (DR-24).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from DealerCredit c where c.dealer.id = :dealerId")
    Optional<DealerCredit> findByDealerIdForUpdate(@Param("dealerId") Long dealerId);
}
