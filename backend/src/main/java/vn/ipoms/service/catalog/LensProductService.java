package vn.ipoms.service.catalog;

import java.util.List;

import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.request.catalog.SaveLensProductRequest;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.entity.enums.LensProductStatus;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.catalog.LensProductFilter;

public interface LensProductService {

    /** Every ACTIVE lens sorted by name, for the order form; loaded once and cached by the client. */
    List<LensProductResponse> getLensProducts();

    PageResponse<LensProductResponse> getAdminLensProducts(String keyword, LensProductStatus status,
                                                            Pageable pageable);

    PageResponse<LensProductResponse> search(LensProductFilter filter, Pageable pageable);

    LensProductResponse create(SaveLensProductRequest request);

    LensProductResponse update(Long id, SaveLensProductRequest request);

    LensProductResponse activate(Long id, Integer version, String reason);

    LensProductResponse deactivate(Long id, Integer version, String reason);
}
