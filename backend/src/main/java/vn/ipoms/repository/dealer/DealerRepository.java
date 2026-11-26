package vn.ipoms.repository.dealer;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.dealer.Dealer;
import java.math.BigDecimal;

public interface DealerRepository extends JpaRepository<Dealer, Long>, JpaSpecificationExecutor<Dealer> {

    boolean existsByTaxCode(String taxCode);

    Optional<Dealer> findByTaxCode(String taxCode);

    Optional<Dealer> findByDealerCodeIgnoreCase(String dealerCode);

    boolean existsByPhone(String phone);

    Optional<Dealer> findFirstByPhoneOrderByIdAsc(String phone);

    /** Dealer whose head-office account is this user (data scope of a DEALER account). */
    Optional<Dealer> findByHeadOfficeUserId(Long userId);

    /** Loads the dealer with its head-office login account for the detail view. */
    @EntityGraph(attributePaths = "headOfficeUser")
    Optional<Dealer> findWithHeadOfficeUserById(Long id);

    /**
     * Dealer row locked with SELECT ... FOR UPDATE while an order is submitted, so two
     * submissions of the same dealer check credit one after the other (DR-24).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Dealer d where d.id = :id")
    Optional<Dealer> findByIdForUpdate(@Param("id") Long id);

    long countByCreditLimitLessThan(BigDecimal creditLimit);

    long countByCreditLimitGreaterThan(BigDecimal creditLimit);

    boolean existsByDealerCodeIgnoreCase(String dealerCode);

    boolean existsByDealerCodeIgnoreCaseAndIdNot(String dealerCode, Long id);
}
