package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.RefractiveIndex;
import java.util.Optional;

public interface RefractiveIndexRepository extends JpaRepository<RefractiveIndex, Long> {
    Optional<RefractiveIndex> findByNameIgnoreCase(String name);
}
