package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.ColorFeature;

public interface ColorFeatureRepository extends JpaRepository<ColorFeature, Long> {
}
