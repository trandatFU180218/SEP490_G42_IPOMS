package vn.ipoms.service.catalog;

import java.util.List;

import vn.ipoms.dto.response.catalog.LensProductResponse;

public interface LensProductService {

    /** Every ACTIVE lens sorted by name, for the order form; loaded once and cached by the client. */
    List<LensProductResponse> getLensProducts();
}
