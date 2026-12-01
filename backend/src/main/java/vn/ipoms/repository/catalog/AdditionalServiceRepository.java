package vn.ipoms.repository.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.enums.ActiveStatus;

public interface AdditionalServiceRepository extends JpaRepository<AdditionalService, Long> {

    @Override
    @EntityGraph(attributePaths = "serviceGroup")
    Optional<AdditionalService> findById(Long id);

    @EntityGraph(attributePaths = "serviceGroup")
    List<AdditionalService> findAllByOrderByServiceGroupNameAscNameAsc();

    boolean existsByServiceCode(String serviceCode);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByServiceCodeAndIdNot(String serviceCode, Long id);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /**
     * Services picked in an order, in one query. The service compares the size with the
     * requested ids to detect unknown or INACTIVE services.
     */
    List<AdditionalService> findByIdInAndStatus(Collection<Long> ids, ActiveStatus status);

    /** The service added automatically when an eye exceeds the technical limit (at most one ACTIVE). */
    Optional<AdditionalService> findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus status);

    /** Every service with this status and its group (no lens given). */
    @EntityGraph(attributePaths = "serviceGroup")
    List<AdditionalService> findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus status);

    /**
     * Services a user may pick for one lens. The over-limit service is left out: the server adds
     * it at submission after the user confirms the extra cost. A service with no rule fits every
     * lens; otherwise at least one rule must match its type, index and photochromic compatibility.
     */
    @Query("""
            select s from AdditionalService s
            join fetch s.serviceGroup g
            where s.status = :status
              and s.mandatoryOverLimit = false
              and (
                  not exists (select r.id from ServiceRule r where r.additionalService = s)
                  or exists (
                      select r.id from ServiceRule r
                      where r.additionalService = s
                        and (r.lensType is null or r.lensType.id = :lensTypeId)
                        and (r.minIndexValue is null or r.minIndexValue <= :indexValue)
                        and (:photochromic = false or r.photochromicAllowed = true)
                        and (:photochromic = true or r.photochromicRequired = false))
              )
            order by g.name, s.name
            """)
    List<AdditionalService> findSelectableForLens(@Param("status") ActiveStatus status,
                                                  @Param("lensTypeId") Long lensTypeId,
                                                  @Param("indexValue") BigDecimal indexValue,
                                                  @Param("photochromic") boolean photochromic);
}
