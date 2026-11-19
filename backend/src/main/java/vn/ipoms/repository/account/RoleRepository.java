package vn.ipoms.repository.account;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.Role;

public interface RoleRepository extends JpaRepository<Role, Long> {
}
