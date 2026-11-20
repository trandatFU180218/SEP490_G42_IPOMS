package vn.ipoms.service.report;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.ProductionSourceFilter;
import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;

public interface ProductionStatisticsService {
    ProductionStatisticsResponse getStatistics(ProductionStatisticsFilter filter);
    PageResponse<ProductionStatisticsResponse.SourceRow> getSources(ProductionSourceFilter filter, Pageable pageable);
    byte[] export(ProductionStatisticsFilter filter);
}
