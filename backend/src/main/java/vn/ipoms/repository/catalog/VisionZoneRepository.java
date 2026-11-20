package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.VisionZone;
import java.util.Optional;

public interface VisionZoneRepository extends JpaRepository<VisionZone, Long> {
    Optional<VisionZone> findByNameIgnoreCase(String name);
}
