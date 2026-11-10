package vn.ipoms.repository.dealer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.dealer.Branch;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    /** A branch only if it belongs to this dealer, so an id from another chain is not found. */
    Optional<Branch> findByIdAndDealerId(Long id, Long dealerId);
}
