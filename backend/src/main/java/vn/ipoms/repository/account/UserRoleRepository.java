package vn.ipoms.repository.account;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRoleId> {

    boolean existsByRoleId(Long roleId);

    /**
     * Assigned accounts per role, counted over every user_role row (inactive accounts included),
     * the same condition {@link #existsByRoleId} uses to block deleting a role.
     */
    @Query("""
            select ur.id.roleId as roleId, count(ur) as total
            from UserRole ur
            group by ur.id.roleId
            """)
    List<RoleUserCount> countUsersGroupByRole();

    interface RoleUserCount {

        Long getRoleId();

        long getTotal();
    }
}
