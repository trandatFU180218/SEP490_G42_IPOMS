package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensColor;
import java.util.Optional;

public interface LensColorRepository extends JpaRepository<LensColor, Long> {
    Optional<LensColor> findByNameIgnoreCase(String name);
}
