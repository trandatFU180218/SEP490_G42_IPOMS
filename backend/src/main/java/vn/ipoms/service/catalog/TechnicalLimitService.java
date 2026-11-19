package vn.ipoms.service.catalog;

import java.util.List;

import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;

public interface TechnicalLimitService {

    List<TechnicalLimitResponse> getActiveLimits();
}
