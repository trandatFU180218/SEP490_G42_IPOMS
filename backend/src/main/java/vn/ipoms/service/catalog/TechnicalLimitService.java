package vn.ipoms.service.catalog;

import vn.ipoms.dto.request.catalog.SaveTechnicalLimitRequest;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;

import java.util.List;

public interface TechnicalLimitService {

    /** Active limits exposed to the RX order form. */
    List<TechnicalLimitResponse> getActiveLimits();

    List<TechnicalLimitResponse> getAll();

    TechnicalLimitResponse create(SaveTechnicalLimitRequest request);

    TechnicalLimitResponse update(Long id, SaveTechnicalLimitRequest request);

    void deactivate(Long id, Integer version, String reason);
}
