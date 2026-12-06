package vn.ipoms.repository.account;

import java.util.List;
import java.util.Collection;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.account.Employee;

public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {

    @Override
    @EntityGraph(attributePaths = {"user"})
    Page<Employee> findAll(Specification<Employee> spec, Pageable pageable);

    /** Station login: the employee with its web account and roles. */
    @EntityGraph(attributePaths = {"user", "user.userRoles", "user.userRoles.role"})
    Optional<Employee> findByEmployeeCode(String employeeCode);

    /** The employee owning a web account, if any (dealer and branch accounts have none). */
    Optional<Employee> findByUserId(Long userId);

    List<Employee> findByUserIdIn(Collection<Long> userIds);

    boolean existsByUserId(Long userId);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    boolean existsByEmployeeCodeIgnoreCaseAndIdNot(String employeeCode, Long id);

    boolean existsBySalesCodeIgnoreCaseAndIdNot(String salesCode, Long id);

    /** UC-AC-04: an active Sales employee whose login account is active and not deleted (same rule as the Sales list). */
    @Query("""
            select case when count(e) > 0 then true else false end from Employee e
            join e.user u join u.userRoles ur left join ur.role.baseRole base
            where e.id = :employeeId and e.status = vn.ipoms.entity.enums.ActiveStatus.ACTIVE
              and u.status = vn.ipoms.entity.enums.UserAccountStatus.ACTIVE and u.deletedAt is null
              and ur.role.active = true and ur.role.deletedAt is null
              and (ur.role.code = 'SALES' or base.code = 'SALES')
            """)
    boolean isActiveSales(@Param("employeeId") Long employeeId);

    @Query("""
            select distinct new vn.ipoms.dto.response.account.EmployeeLookupResponse(
                e.id, e.employeeCode, e.fullName, 'SALES')
              from Employee e join e.user u join u.userRoles ur left join ur.role.baseRole base
             where e.status = vn.ipoms.entity.enums.ActiveStatus.ACTIVE
               and u.status = vn.ipoms.entity.enums.UserAccountStatus.ACTIVE and u.deletedAt is null
               and ur.role.active = true and ur.role.deletedAt is null
               and (ur.role.code = 'SALES' or base.code = 'SALES')
             order by e.employeeCode
            """)
    java.util.List<vn.ipoms.dto.response.account.EmployeeLookupResponse> findActiveSalesForDelivery();

    @Query("""
            select new vn.ipoms.dto.response.account.EmployeeLookupResponse(
                e.id, e.employeeCode, e.fullName, nullif(trim(e.position), ''))
              from Employee e
             where e.status = vn.ipoms.entity.enums.ActiveStatus.ACTIVE
               and e.department = 'PRODUCTION'
             order by e.employeeCode
            """)
    java.util.List<vn.ipoms.dto.response.account.EmployeeLookupResponse> findActiveProductionForLookup();
}
