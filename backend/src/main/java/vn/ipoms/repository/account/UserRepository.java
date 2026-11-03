package vn.ipoms.repository.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.User;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Login by user name; also used to reload the principal on every JWT request. */
    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByUserName(String userName);

    /** Login by email. */
    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByEmailIgnoreCase(String email);

    /** Station login: the account linked to the employee with this code. */
    @EntityGraph(attributePaths = {"roles", "employee"})
    Optional<User> findByEmployeeEmployeeCode(String employeeCode);
}
