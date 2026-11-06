package vn.ipoms.service.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Lens;
import vn.ipoms.entity.catalog.TechnicalLimit;

public interface CatalogService {

    /** Throws RESOURCE_NOT_FOUND when the lens does not exist. */
    Lens getLens(Long lensId);

    /** Throws RESOURCE_NOT_FOUND when any id is missing or the service is not active. */
    List<AdditionalService> getActiveServices(Collection<Long> serviceIds);

    /** Throws RESOURCE_NOT_FOUND when no active service has this code. */
    AdditionalService getActiveServiceByCode(String serviceCode);

    /** The producible range for the lens's type and index; empty when none is configured. */
    Optional<TechnicalLimit> findTechnicalLimit(Lens lens);
}
