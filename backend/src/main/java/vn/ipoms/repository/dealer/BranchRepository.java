package vn.ipoms.repository.dealer;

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
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.enums.ActiveStatus;

public interface BranchRepository extends JpaRepository<Branch, Long>, JpaSpecificationExecutor<Branch> {

    @Query("""
            select b.dealer.id as dealerId, count(b) as branchCount
            from Branch b
            where b.dealer.id in :dealerIds
            group by b.dealer.id
            """)
    List<DealerBranchCount> countBranchesByDealerIds(
            @Param("dealerIds") Collection<Long> dealerIds);

    interface DealerBranchCount {

        Long getDealerId();

        long getBranchCount();
    }

    @Override
    @EntityGraph(attributePaths = "user")
    Page<Branch> findAll(Specification<Branch> specification, Pageable pageable);

    /** A branch only if it belongs to this dealer, so an id from another chain is not found. */
    Optional<Branch> findByIdAndDealerId(Long id, Long dealerId);

    /** Checks whether this dealer already has a branch with the given name. */
    boolean existsByDealerIdAndNameIgnoreCase(Long dealerId, String name);

    /** Reads the branch codes of a dealer while the caller holds the dealer lock. */
    @Query("""
            select b.branchCode
            from Branch b
            where b.dealer.id = :dealerId
            """)
    List<String> findBranchCodesByDealerId(@Param("dealerId") Long dealerId);

    /** Branch whose ordering account is this user (data scope of a BRANCH account). */
    Optional<Branch> findByUserId(Long userId);

    /** Branches of a dealer with this status, for the branch dropdown of the order form. */
    List<Branch> findByDealerIdAndStatusOrderByBranchCodeAsc(Long dealerId, ActiveStatus status);

    boolean existsByDealerIdAndStatus(Long dealerId, ActiveStatus status);

    List<Branch> findByDealerIdOrderByBranchCodeAsc(Long dealerId);

    long countByDealerId(Long dealerId);
}
