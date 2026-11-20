package vn.ipoms.repository.account;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.Permission;

import java.util.List;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    List<Permission> findAllByOrderByPermissionGroupAscCodeAsc();
}
