package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensDesign;
import java.util.Optional;

public interface LensDesignRepository extends JpaRepository<LensDesign, Long> {
    Optional<LensDesign> findByNameIgnoreCase(String name);
}
