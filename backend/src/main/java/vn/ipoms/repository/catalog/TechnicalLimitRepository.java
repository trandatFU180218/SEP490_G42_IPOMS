package vn.ipoms.repository.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.TechnicalLimit;

public interface TechnicalLimitRepository extends JpaRepository<TechnicalLimit, Long> {

    /** The producible range of one lens type x index; empty means none configured (MSG29). */
    Optional<TechnicalLimit> findByRefractiveIndexIdAndLensTypeId(Long refractiveIndexId, Long lensTypeId);
}
