package vn.ipoms.service.catalog;

import java.util.List;

import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;

/** Catalog data the order form loads once and caches; not limited by dealer scope. */
public interface CatalogService {

    /** Every ACTIVE lens, sorted by name. */
    List<LensProductResponse> getLensProducts();

    /** Every active technical limit. */
    List<TechnicalLimitResponse> getTechnicalLimits();

    /** Every ACTIVE additional service with its rules, sorted by group then name. */
    List<AdditionalServiceResponse> getAdditionalServices();
}
