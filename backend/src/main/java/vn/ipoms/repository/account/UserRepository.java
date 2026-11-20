package vn.ipoms.repository.account;

import java.util.Optional;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.account.User;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    @Override
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role", "userRoles.role.baseRole", "userRoles.role.permissions"})
    Page<User> findAll(Specification<User> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role", "userRoles.role.baseRole", "userRoles.role.permissions"})
    Optional<User> findById(Long id);

    /** Login by user name; also used to reload the principal on every JWT request. */
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role", "userRoles.role.baseRole",
            "userRoles.role.permissions"})
    Optional<User> findByUsername(String username);

    /** Login by email. */
    @EntityGraph(attributePaths = {"userRoles", "userRoles.role", "userRoles.role.baseRole",
            "userRoles.role.permissions"})
    Optional<User> findByEmailIgnoreCase(String email);

    /** Locks the account while a setup token is issued or consumed. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            select count(distinct u.id) from User u
            join u.userRoles ur
            left join ur.role.baseRole base
            where u.status = :status and u.deletedAt is null
              and ur.role.active = true and ur.role.deletedAt is null
              and (ur.role.id = :adminRoleId or base.id = :adminRoleId)
            """)
    long countActiveUsersWithBaseRole(@Param("status") UserAccountStatus status,
                                      @Param("adminRoleId") Long adminRoleId);

    /** Active recipients that hold a default role or a custom role based on it. */
    @Query("""
            select distinct u from User u
            join u.userRoles ur
            left join ur.role.baseRole base
            where u.status = vn.ipoms.entity.enums.UserAccountStatus.ACTIVE
              and u.deletedAt is null and u.email is not null
              and ur.role.active = true and ur.role.deletedAt is null
              and (ur.role.code = :roleCode or base.code = :roleCode)
            """)
    List<User> findActiveRecipientsByRoleCode(@Param("roleCode") String roleCode);
}
