package vn.ipoms.service.report.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.dto.response.report.DashboardResponses.NamedCount;
import vn.ipoms.repository.report.BlankReportRepository;
import vn.ipoms.repository.report.ReportRows.BlankUsage;

/** The Blanks screen: blanks used on JOBs and lost to Remakes (UC-DR-03, GBR-DR-06). */
@Component
@RequiredArgsConstructor
class BlankDashboard {

    private final BlankReportRepository blankRepository;
    private final DashboardMetaReader metaReader;

    DashboardResponses.Blanks read(DashboardFilter filter) {
        String group = filter.getLensGroup();
        var current = blankRepository.blankRows(filter.getFrom(), filter.getTo(), group);
        var previous = blankRepository.blankRows(filter.getCompareFrom(), filter.getCompareTo(), group);

        return new DashboardResponses.Blanks(metaReader.read(filter), blankRepository.firstBlankDate(),
                blankTiles(current, previous),
                usedByIndexAndBase(current),
                blanksUsedBy(current, DashboardRules::diaLabel),
                blanksUsedBy(current, DashboardRules::addLabel),
                blanksUsedBy(current, BlankUsage::brand),
                lossByFamily(current));
    }

    private static DashboardResponses.BlankTiles blankTiles(List<BlankUsage> current, List<BlankUsage> previous) {
        Compared used = DashboardFigures.compared(DashboardRules.total(current, BlankUsage::used),
                DashboardRules.total(previous, BlankUsage::used));
        Compared remake = DashboardFigures.compared(DashboardRules.total(current, BlankUsage::remake),
                DashboardRules.total(previous, BlankUsage::remake));

        return new DashboardResponses.BlankTiles(used, remake);
    }

    /** Blanks without a base cannot be placed in the heat map. */
    private static List<DashboardResponses.IndexBase> usedByIndexAndBase(List<BlankUsage> rows) {
        Map<String, DashboardResponses.IndexBase> cells = new LinkedHashMap<>();
        for (BlankUsage row : rows) {
            if (row.base() != null) {
                cells.merge(row.index() + "|" + row.base(),
                        new DashboardResponses.IndexBase(row.index(), row.base(), row.used()),
                        (a, b) -> new DashboardResponses.IndexBase(a.index(), a.base(), a.count() + b.count()));
            }
        }

        return new ArrayList<>(cells.values());
    }

    private static List<DashboardResponses.BlankLoss> lossByFamily(List<BlankUsage> rows) {
        Map<String, DashboardResponses.BlankLoss> families = new LinkedHashMap<>();
        for (BlankUsage row : rows) {
            families.merge(row.family(),
                    new DashboardResponses.BlankLoss(row.family(), row.used(), row.remake()),
                    (a, b) -> new DashboardResponses.BlankLoss(a.family(), a.used() + b.used(),
                            a.remake() + b.remake()));
        }

        return new ArrayList<>(families.values());
    }

    private static List<NamedCount> blanksUsedBy(List<BlankUsage> rows, Function<BlankUsage, String> label) {
        return DashboardRules.series(rows, label, BlankUsage::used).entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey(), entry.getKey(), entry.getValue().longValue())).toList();
    }
}
