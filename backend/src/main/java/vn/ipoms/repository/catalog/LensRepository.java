package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.Lens;

public interface LensRepository extends JpaRepository<Lens, Long> {
}
