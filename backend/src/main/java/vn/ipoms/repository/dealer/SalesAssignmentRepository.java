package vn.ipoms.repository.dealer;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.dealer.SalesAssignment;

public interface SalesAssignmentRepository extends JpaRepository<SalesAssignment, Long> {

    /** Whether the Sales owning this web account is currently in charge of the dealer (end_at IS NULL). */
    boolean existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(Long dealerId, Long userId);
}
