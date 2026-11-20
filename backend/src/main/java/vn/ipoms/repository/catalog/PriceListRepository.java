package vn.ipoms.repository.catalog;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ipoms.entity.catalog.PriceList;
import vn.ipoms.entity.enums.PriceListStatus;

public interface PriceListRepository extends JpaRepository<PriceList, Long>, JpaSpecificationExecutor<PriceList> {
    @Override
    @EntityGraph(attributePaths = {"publishedBy"})
    Page<PriceList> findAll(Specification<PriceList> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"publishedBy", "items", "items.lensProduct", "items.additionalService"})
    Optional<PriceList> findWithItemsById(Long id);

    boolean existsByVersionCodeIgnoreCase(String versionCode);
    boolean existsByVersionCodeIgnoreCaseAndIdNot(String versionCode, Long id);
    boolean existsByEffectiveFromAndStatusAndIdNot(LocalDate date, PriceListStatus status, Long id);

    @EntityGraph(attributePaths = {"items", "items.lensProduct", "items.additionalService"})
    List<PriceList> findByStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromAsc(
            PriceListStatus status, LocalDate date);
}
