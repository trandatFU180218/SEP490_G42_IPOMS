package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensType;
import java.util.Optional;

public interface LensTypeRepository extends JpaRepository<LensType, Long> {
    Optional<LensType> findByNameIgnoreCase(String name);
}
