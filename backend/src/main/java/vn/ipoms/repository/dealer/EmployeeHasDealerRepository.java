package vn.ipoms.repository.dealer;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.EmployeeHasDealer;
import vn.ipoms.entity.dealer.EmployeeHasDealerId;

public interface EmployeeHasDealerRepository extends JpaRepository<EmployeeHasDealer, EmployeeHasDealerId> {

    /** Dealers currently assigned to the Sales who owns this login account (end_time is null). */
    @Query("""
            select ehd.dealer.id
            from EmployeeHasDealer ehd, User u
            where u.id = :userId
              and u.employee = ehd.employee
              and ehd.endTime is null
            """)
    List<Long> findActiveDealerIdsByUserId(@Param("userId") Long userId);

    @Query("""
            select count(ehd) > 0
            from EmployeeHasDealer ehd, User u
            where u.id = :userId
              and u.employee = ehd.employee
              and ehd.dealer.id = :dealerId
              and ehd.endTime is null
            """)
    boolean existsActiveAssignment(@Param("userId") Long userId, @Param("dealerId") Long dealerId);

    /** The Sales currently in charge of a dealer; a dealer has at most one (DR-18). */
    @Query("""
            select ehd.employee
            from EmployeeHasDealer ehd
            where ehd.dealer.id = :dealerId
              and ehd.endTime is null
            """)
    Optional<Employee> findActiveSalesByDealerId(@Param("dealerId") Long dealerId);
}
