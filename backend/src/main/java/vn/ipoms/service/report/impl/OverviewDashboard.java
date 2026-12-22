package vn.ipoms.service.report.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.entity.enums.LensGroup;
import vn.ipoms.repository.report.OverviewReportRepository;

/** The overview screen (UC-DR-01, GBR-DR-03 / 04). */
@Component
@RequiredArgsConstructor
class OverviewDashboard {

    private final OverviewReportRepository overviewRepository;
    private final DashboardMetaReader metaReader;

    DashboardResponses.Overview read(DashboardFilter filter) {
        var meta = metaReader.read(filter);
        LocalDate from = filter.getFrom();
        LocalDate to = filter.getTo();
        String group = filter.getLensGroup();

        return new DashboardResponses.Overview(meta, overviewTiles(filter),
                DashboardFigures.named(overviewRepository.warrantyByResult(from, to, group)),
                defectTrend(filter),
                outputByMonth(filter),
                DashboardFigures.named(overviewRepository.defectGroups(from, to, group)),
                revenueByDesign(filter),
                alerts(filter, meta.thresholds()));
    }

    private DashboardResponses.Tiles overviewTiles(DashboardFilter filter) {
        String group = filter.getLensGroup();
        Compared revenue = DashboardAccess.hidesCommercialData() ? new Compared(null, null)
                : DashboardFigures.compared(filter, (from, to) -> overviewRepository.revenue(from, to, group));

        return new DashboardResponses.Tiles(
                DashboardFigures.comparedCount(filter, (from, to) -> overviewRepository.produced(from, to, group)),
                revenue,
                DashboardFigures.comparedCount(filter, (from, to) ->
                        overviewRepository.deliveredPairs(from, to, group)),
                DashboardFigures.comparedCount(filter, (from, to) ->
                        overviewRepository.warrantyCases(from, to, group)),
                DashboardFigures.comparedCount(filter, (from, to) ->
                        overviewRepository.defectiveLenses(from, to, group)));
    }

    private List<DashboardResponses.MonthDefect> defectTrend(DashboardFilter filter) {
        return overviewRepository.monthlyDefects(filter.getFrom(), filter.getTo(), filter.getLensGroup()).stream()
                .map(row -> new DashboardResponses.MonthDefect(row.month(), row.lenses(), row.defects()))
                .toList();
    }

    /** One row per month with a column per lens group, 0 for a group without output. */
    private List<Map<String, Object>> outputByMonth(DashboardFilter filter) {
        Map<String, Map<String, Object>> months = new LinkedHashMap<>();
        for (var row : overviewRepository.outputByGroup(filter.getFrom(), filter.getTo(), filter.getLensGroup())) {
            months.computeIfAbsent(row.month(), OverviewDashboard::emptyMonth).put(row.lensGroup(), row.count());
        }

        return new ArrayList<>(months.values());
    }

    private static Map<String, Object> emptyMonth(String month) {
        Map<String, Object> columns = new LinkedHashMap<>();
        columns.put("month", month);

        for (LensGroup lensGroup : LensGroup.values()) {
            columns.put(lensGroup.name(), 0L);
        }

        return columns;
    }

    private List<DashboardResponses.DesignRevenue> revenueByDesign(DashboardFilter filter) {
        if (DashboardAccess.hidesCommercialData()) {
            return List.of();
        }

        return overviewRepository.revenueByDesign(filter.getFrom(), filter.getTo(), filter.getLensGroup()).stream()
                .map(row -> new DashboardResponses.DesignRevenue(row.design(), row.revenue()))
                .toList();
    }

    private List<DashboardResponses.Alert> alerts(DashboardFilter filter, DashboardResponses.Thresholds thresholds) {
        return overviewRepository.designIndexDefects(filter.getFrom(), filter.getTo(), filter.getLensGroup()).stream()
                .filter(row -> DashboardRules.reachesAlert(row, thresholds))
                .map(row -> new DashboardResponses.Alert(row.design(), row.index(), row.lenses(), row.defects()))
                .toList();
    }
}
