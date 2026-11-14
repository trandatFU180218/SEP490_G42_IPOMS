package vn.ipoms.repository.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.enums.ActiveStatus;

public interface AdditionalServiceRepository extends JpaRepository<AdditionalService, Long> {

    /**
     * Services picked in an order, in one query. The service compares the size with the
     * requested ids to detect unknown or INACTIVE services.
     */
    List<AdditionalService> findByIdInAndStatus(Collection<Long> ids, ActiveStatus status);

    /** The service added automatically when an eye exceeds the technical limit (at most one ACTIVE). */
    Optional<AdditionalService> findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus status);

    /** Services offered in the order form with their group, cached by the client. */
    @EntityGraph(attributePaths = "serviceGroup")
    List<AdditionalService> findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus status);
}
