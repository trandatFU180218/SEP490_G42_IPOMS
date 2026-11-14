package vn.ipoms.repository.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.LensProductStatus;

public interface LensProductRepository extends JpaRepository<LensProduct, Long> {

    /**
     * Whole lens catalog of the order form, cached by the client. Every relation whose name
     * is shown is fetched in the same query to avoid N+1.
     */
    @EntityGraph(attributePaths = {"brand", "lensType", "lensDesign", "refractiveIndex",
            "coating", "colorFeature"})
    List<LensProduct> findByStatusOrderByNameDaisyAsc(LensProductStatus status);
}
