package vn.ipoms.service.catalog;

import vn.ipoms.dto.response.catalog.CatalogAttributesResponse;

public interface CatalogAttributeService {

    /** All lookup tables of the lens catalog, one query each; sorted by name, refractive indexes by value. */
    CatalogAttributesResponse getAttributes();
}
