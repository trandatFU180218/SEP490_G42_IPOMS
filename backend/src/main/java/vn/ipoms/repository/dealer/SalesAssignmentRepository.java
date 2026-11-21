package vn.ipoms.repository.dealer;

import java.util.Collection;
import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.SalesAssignment;

public interface SalesAssignmentRepository extends JpaRepository<SalesAssignment, Long> {

    /** Whether the Sales owning this web account is currently in charge of the dealer (end_at IS NULL). */
    boolean existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(Long dealerId, Long userId);

    /**
     * Current Sales in charge of the dealer (end_at IS NULL, one row per dealer: DR-18), only
     * while the employee is ACTIVE; empty when none is assigned or the Sales has left.
     */
    @Query("""
            select sa.salesEmployee from SalesAssignment sa
            where sa.dealer.id = :dealerId and sa.endAt is null
              and sa.salesEmployee.status = vn.ipoms.entity.enums.ActiveStatus.ACTIVE
            """)
    Optional<Employee> findCurrentActiveSales(@Param("dealerId") Long dealerId);

    @Query("""
            select sa from SalesAssignment sa
            join fetch sa.salesEmployee employee
            where sa.dealer.id in :dealerIds and sa.endAt is null
              and employee.status = vn.ipoms.entity.enums.ActiveStatus.ACTIVE
            """)
    List<SalesAssignment> findCurrentActiveSalesByDealerIds(
            @Param("dealerIds") Collection<Long> dealerIds);

    @Query("""
            select sa from SalesAssignment sa
            join fetch sa.salesEmployee employee
            left join fetch sa.assignedBy
            where sa.dealer.id = :dealerId
            order by sa.startAt desc
            """)
    List<SalesAssignment> findHistoryByDealerId(@Param("dealerId") Long dealerId);

    Optional<SalesAssignment> findFirstByDealerIdAndEndAtIsNull(Long dealerId);
}
