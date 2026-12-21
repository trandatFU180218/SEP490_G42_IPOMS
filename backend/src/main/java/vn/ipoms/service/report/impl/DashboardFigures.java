package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BiFunction;

import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.dto.response.report.DashboardResponses.NamedCount;
import vn.ipoms.repository.report.ReportRows;

/** Builds the compared and named figures of the dashboard responses. */
final class DashboardFigures {

    private DashboardFigures() {
    }

    static Compared comparedCount(DashboardFilter filter, BiFunction<LocalDate, LocalDate, Long> figure) {
        return compared(filter, (from, to) -> BigDecimal.valueOf(figure.apply(from, to)));
    }

    static Compared compared(DashboardFilter filter, BiFunction<LocalDate, LocalDate, BigDecimal> figure) {
        return new Compared(figure.apply(filter.getFrom(), filter.getTo()),
                figure.apply(filter.getCompareFrom(), filter.getCompareTo()));
    }

    static Compared compared(long current, long previous) {
        return new Compared(BigDecimal.valueOf(current), BigDecimal.valueOf(previous));
    }

    static List<NamedCount> named(List<ReportRows.NamedCount> rows) {
        return rows.stream().map(row -> new NamedCount(row.key(), row.name(), row.count())).toList();
    }
}
