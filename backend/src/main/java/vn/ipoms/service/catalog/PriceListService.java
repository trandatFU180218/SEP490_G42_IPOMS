package vn.ipoms.service.catalog;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.PriceListFilter;
import vn.ipoms.dto.request.catalog.PublishPriceListRequest;
import vn.ipoms.dto.request.catalog.SavePriceListRequest;
import vn.ipoms.dto.response.catalog.PriceListResponse;

public interface PriceListService {
    PageResponse<PriceListResponse> getPriceLists(PriceListFilter filter, Pageable pageable);
    PriceListResponse getPriceList(Long id);
    PriceListResponse create(SavePriceListRequest request);
    PriceListResponse update(Long id, SavePriceListRequest request);
    PriceListResponse publish(Long id, PublishPriceListRequest request);
    void activateDuePriceLists();
}
