package vn.ipoms.repository.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.Employee;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    /** Station login: the employee with its web account and roles. */
    @EntityGraph(attributePaths = {"user", "user.userRoles", "user.userRoles.role"})
    Optional<Employee> findByEmployeeCode(String employeeCode);

    /** The employee owning a web account, if any (dealer and branch accounts have none). */
    Optional<Employee> findByUserId(Long userId);
}
