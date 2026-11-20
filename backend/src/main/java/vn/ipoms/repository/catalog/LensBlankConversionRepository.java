package vn.ipoms.repository.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.catalog.LensBlankConversion;

public interface LensBlankConversionRepository extends JpaRepository<LensBlankConversion, Long> {
    @Query("select count(c) from LensBlankConversion c where c.lensProduct.id=:lensId and c.catalogImport.current=true")
    long countCurrentByLensId(@Param("lensId") Long lensId);

    @EntityGraph(attributePaths = {"lensProduct", "blank"})
    List<LensBlankConversion> findByCatalogImportIdOrderByLensProductDaisyCodeAsc(Long importId);

    long countByCatalogImportId(Long importId);
}
