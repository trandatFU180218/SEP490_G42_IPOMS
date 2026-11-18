package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.Coating;

import java.util.List;

public interface CoatingRepository extends JpaRepository<Coating, Long> {

    List<Coating> findByHasArCoat(boolean hasArCoat);
}
