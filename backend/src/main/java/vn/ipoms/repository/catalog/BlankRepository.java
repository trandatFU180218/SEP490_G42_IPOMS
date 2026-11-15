package vn.ipoms.repository.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.catalog.Blank;

import java.util.List;
import java.util.Optional;

public interface BlankRepository extends JpaRepository<Blank, Long> {

    @Query("SELECT lbc.blank FROM LensBlankConversion lbc WHERE lbc.lensProduct.id = :productId")
    List<Blank> findCompatibleBlanks(@Param("productId") Long productId);

    Optional<Blank> findByBlankCode(String blankCode);
}
