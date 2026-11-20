package vn.ipoms.service.report;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;

public interface DashboardService {
    DashboardResponses.Overview overview(DashboardFilter filter);
    DashboardResponses.Products products(DashboardFilter filter);
    DashboardResponses.Blanks blanks(DashboardFilter filter);
    DashboardResponses.RxTechnical rxTechnical(DashboardFilter filter);
    PageResponse<DashboardResponses.SourceRow> sources(DashboardSourceFilter filter, Pageable pageable);
    byte[] export(String screen, DashboardExportFilter filter);
}
