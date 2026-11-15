package vn.ipoms.repository.dealer;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.dealer.Dealer;

public interface DealerRepository extends JpaRepository<Dealer, Long>, JpaSpecificationExecutor<Dealer> {

    /** Dealer whose head-office account is this user (data scope of a DEALER account). */
    Optional<Dealer> findByHeadOfficeUserId(Long userId);

    /**
     * Dealer row locked with SELECT ... FOR UPDATE while an order is submitted, so two
     * submissions of the same dealer read and update credit_used one after the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Dealer d where d.id = :id")
    Optional<Dealer> findByIdForUpdate(@Param("id") Long id);
}
