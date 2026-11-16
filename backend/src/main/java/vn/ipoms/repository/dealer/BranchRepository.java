package vn.ipoms.repository.dealer;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.enums.ActiveStatus;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    /** A branch only if it belongs to this dealer, so an id from another chain is not found. */
    Optional<Branch> findByIdAndDealerId(Long id, Long dealerId);

    /** Branch whose ordering account is this user (data scope of a BRANCH account). */
    Optional<Branch> findByUserId(Long userId);

    /** Branches of a dealer with this status, for the branch dropdown of the order form. */
    List<Branch> findByDealerIdAndStatusOrderByBranchCodeAsc(Long dealerId, ActiveStatus status);
}
