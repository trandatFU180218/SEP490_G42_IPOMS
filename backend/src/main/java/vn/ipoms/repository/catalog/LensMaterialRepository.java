package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensMaterial;
import java.util.Optional;

public interface LensMaterialRepository extends JpaRepository<LensMaterial, Long> {
    Optional<LensMaterial> findByNameIgnoreCase(String name);
}
