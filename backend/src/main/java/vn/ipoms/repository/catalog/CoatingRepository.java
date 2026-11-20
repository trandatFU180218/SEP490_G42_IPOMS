package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.Coating;

import java.util.List;
import java.util.Optional;

public interface CoatingRepository extends JpaRepository<Coating, Long> {

    List<Coating> findByHasArCoat(boolean hasArCoat);

    Optional<Coating> findByNameIgnoreCase(String name);
}
