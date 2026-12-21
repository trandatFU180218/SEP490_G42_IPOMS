package vn.ipoms.service.report.impl;

import java.time.LocalDate;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.repository.report.OverviewReportRepository;

/** Period, comparison and thresholds sent with every dashboard screen (GBR-DR-02, GBR-DR-04). */
@Component
@RequiredArgsConstructor
class DashboardMetaReader {

    private final OverviewReportRepository overviewRepository;
    private final DashboardThresholds thresholds;

    DashboardResponses.Meta read(DashboardFilter filter) {
        LocalDate from = filter.getCompareFrom();
        LocalDate to = filter.getCompareTo();
        String group = filter.getLensGroup();
        boolean comparisonHasData = overviewRepository.produced(from, to, group) > 0
                || overviewRepository.revenue(from, to, group).signum() > 0;

        return new DashboardResponses.Meta(
                new DashboardResponses.Period(filter.getFrom(), filter.getTo()),
                new DashboardResponses.Period(from, to),
                comparisonHasData, thresholds.read());
    }
}
