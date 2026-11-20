package vn.ipoms.service.catalog;

import java.util.List;

import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.request.catalog.SaveAdditionalServiceRequest;

public interface AdditionalServiceService {

    /**
     * ACTIVE additional services sorted by group then name. With a lens id, only the services
     * the user may pick for that lens (the over-limit service excluded); without, every service.
     */
    List<AdditionalServiceResponse> getAdditionalServices(Long lensProductId, boolean includeInactive);

    AdditionalServiceResponse create(SaveAdditionalServiceRequest request);

    AdditionalServiceResponse update(Long id, SaveAdditionalServiceRequest request);

    void deactivate(Long id, Integer version, String reason);
}
