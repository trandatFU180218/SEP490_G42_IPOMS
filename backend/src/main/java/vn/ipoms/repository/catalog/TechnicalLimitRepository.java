package vn.ipoms.repository.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.catalog.TechnicalLimit;

public interface TechnicalLimitRepository extends JpaRepository<TechnicalLimit, Long> {

    /**
     * Active limits that apply to a lens: the row for its exact design (Smart Thin) and the
     * row for all designs (lens_design_id NULL). The design-specific row comes first, so the
     * service takes the first element; an empty list means no range is configured (MSG29).
     */
    @Query("""
            select t from TechnicalLimit t
            left join t.lensDesign d
            where t.active = true
              and t.lensType.id = :lensTypeId
              and t.refractiveIndex.id = :refractiveIndexId
              and (d.id = :lensDesignId or d is null)
            order by case when d is null then 1 else 0 end
            """)
    List<TechnicalLimit> findApplicable(@Param("lensTypeId") Long lensTypeId,
                                        @Param("refractiveIndexId") Long refractiveIndexId,
                                        @Param("lensDesignId") Long lensDesignId);

    /**
     * Every active limit for the order form, cached by the client. Only the ids of type, index
     * and design are mapped; Hibernate reads them from the FK columns without loading the
     * related rows, so no fetch graph is needed.
     */
    List<TechnicalLimit> findByActiveTrue();
}
