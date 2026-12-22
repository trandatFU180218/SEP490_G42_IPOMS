package vn.ipoms.service.report.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.report.DashboardSourceRepository;
import vn.ipoms.security.SecurityUtils;

/** Source rows behind a dashboard figure, paged (UC-DR-01 step 6.1 and the like). */
@Component
@RequiredArgsConstructor
class DashboardSourceList {

    private final DashboardSourceRepository sourceRepository;

    PageResponse<DashboardResponses.SourceRow> read(DashboardMetric metric, DashboardSourceFilter filter,
            Pageable pageable) {
        // Tiles have no key; every other figure is a chart item.
        if (!metric.isTile() && (filter.getKey() == null || filter.getKey().isBlank())) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        boolean showAmount = SecurityUtils.hasRole("DIRECTOR");
        var query = new DashboardSourceRepository.DashboardSourceQuery(filter.getFrom(), filter.getTo(),
                filter.getLensGroup(), metric, filter.getKey(), filter.getAttribute(), filter.getHeatX(),
                filter.getHeatY());
        var rows = sourceRepository.dashboardSources(query, pageable.getPageSize(), pageable.getOffset()).stream()
                .map(row -> DashboardSourceMapper.sourceRow(row, showAmount)).toList();
        long total = sourceRepository.dashboardSourceCount(query);
        int pages = total == 0 ? 0 : (int) Math.ceil((double) total / pageable.getPageSize());

        return new PageResponse<>(rows, pageable.getPageNumber(), pageable.getPageSize(), total, pages,
                pageable.getPageNumber() + 1 >= pages);
    }
}
