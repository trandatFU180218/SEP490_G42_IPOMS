package vn.ipoms.repository.account;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRoleId> {

    boolean existsByRoleId(Long roleId);
}
