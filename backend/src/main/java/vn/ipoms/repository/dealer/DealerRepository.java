package vn.ipoms.repository.dealer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.dealer.Dealer;

public interface DealerRepository extends JpaRepository<Dealer, Long>, JpaSpecificationExecutor<Dealer> {

    /** Dealer whose head-office account is this user (data scope of a DEALER account). */
    Optional<Dealer> findByHeadOfficeUserId(Long userId);
}
