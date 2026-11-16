package vn.ipoms.repository.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.User;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Login by user name; also used to reload the principal on every JWT request. */
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    Optional<User> findByUsername(String username);

    /** Login by email. */
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role"})
    Optional<User> findByEmailIgnoreCase(String email);
}
