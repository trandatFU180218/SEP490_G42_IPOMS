package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.catalog.Blank;

import java.util.List;
import java.util.Optional;

public interface BlankRepository extends JpaRepository<Blank, Long>, JpaSpecificationExecutor<Blank> {

    @Override
    @EntityGraph(attributePaths = {"catalogImport", "brand", "refractiveIndex", "lensMaterial"})
    Page<Blank> findAll(Specification<Blank> spec, Pageable pageable);

    @Query("""
            SELECT lbc.blank FROM LensBlankConversion lbc
            WHERE lbc.lensProduct.id = :productId AND lbc.catalogImport.current = true
            ORDER BY lbc.blank.blankCode
            """)
    List<Blank> findCompatibleBlanks(@Param("productId") Long productId);

    Optional<Blank> findByBlankCode(String blankCode);

    long countByCatalogImportId(Long importId);

    @EntityGraph(attributePaths = {"brand", "refractiveIndex", "lensMaterial"})
    List<Blank> findByCatalogImportIdOrderByBlankCodeAsc(Long importId);
}
