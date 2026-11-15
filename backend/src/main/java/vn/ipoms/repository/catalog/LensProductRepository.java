package vn.ipoms.repository.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.LensProductStatus;

public interface LensProductRepository extends JpaRepository<LensProduct, Long> {

    /**
     * Whole lens catalog of the order form, cached by the client. Every relation whose name
     * is shown is fetched in the same query to avoid N+1.
     */
    @EntityGraph(attributePaths = {"brand", "lensType", "lensDesign", "visionZone", "refractiveIndex",
            "lensMaterial", "coating", "lensColor", "colorFeature"})
    List<LensProduct> findByStatusOrderByNameDaisyAsc(LensProductStatus status);

    /**
     * One lens picked in the form, used to filter its additional services. Only the refractive
     * index row is loaded (its value is compared with the rules); the lens type id comes from
     * the FK column.
     */
    @EntityGraph(attributePaths = "refractiveIndex")
    Optional<LensProduct> findByIdAndStatus(Long id, LensProductStatus status);
}
