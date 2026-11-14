package vn.ipoms.repository.catalog;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.LensProductStatus;

public interface LensProductRepository extends JpaRepository<LensProduct, Long> {

    /**
     * Lenses picked in an order, loaded in one query with what the technical-limit check needs
     * (type, index, design). The service compares the size with the requested ids to detect
     * unknown or non-ACTIVE lenses.
     */
    @EntityGraph(attributePaths = {"lensType", "refractiveIndex", "lensDesign"})
    List<LensProduct> findByIdInAndStatus(Collection<Long> ids, LensProductStatus status);
}
