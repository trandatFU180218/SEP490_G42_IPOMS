package vn.ipoms.repository.account;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.account.Role;

import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    @EntityGraph(attributePaths = {"baseRole", "permissions"})
    List<Role> findAllByDeletedAtIsNullOrderByDefaultRoleDescNameAsc();

    @EntityGraph(attributePaths = {"baseRole", "permissions"})
    Optional<Role> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
