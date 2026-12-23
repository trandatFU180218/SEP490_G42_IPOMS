package vn.ipoms.service.report.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.service.report.DashboardService;

/** Checks what the user may see and hands each request to the class of its screen. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private final OverviewDashboard overviewDashboard;
    private final ProductDashboard productDashboard;
    private final BlankDashboard blankDashboard;
    private final RxTechnicalDashboard rxTechnicalDashboard;
    private final DashboardSourceList sourceList;
    private final DashboardExcelExport excelExport;

    @Override
    public DashboardResponses.Overview overview(DashboardFilter filter) {
        return overviewDashboard.read(filter);
    }

    @Override
    public DashboardResponses.Products products(DashboardFilter filter) {
        return productDashboard.read(filter);
    }

    @Override
    public DashboardResponses.Blanks blanks(DashboardFilter filter) {
        return blankDashboard.read(filter);
    }

    @Override
    public DashboardResponses.RxTechnical rxTechnical(DashboardFilter filter) {
        return rxTechnicalDashboard.read(filter);
    }

    @Override
    public PageResponse<DashboardResponses.SourceRow> sources(DashboardSourceFilter filter, Pageable pageable) {
        DashboardMetric metric = DashboardAccess.permittedMetric(filter.getScreen(), filter.getMetric());

        return sourceList.read(metric, filter, pageable);
    }

    @Override
    @Transactional
    public byte[] export(String screen, DashboardExportFilter filter) {
        DashboardMetric metric = DashboardAccess.permittedMetric(screen, filter.getMetric());
        if (metric.isCommercial() && DashboardAccess.hidesCommercialData()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return excelExport.export(metric, filter);
    }
}
