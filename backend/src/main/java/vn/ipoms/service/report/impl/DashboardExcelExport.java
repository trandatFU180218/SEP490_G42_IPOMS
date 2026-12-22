package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.NamedCount;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.entity.enums.LensGroup;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.infrastructure.excel.ExcelExporter.WorkbookSheet;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.report.BlankReportRepository;
import vn.ipoms.repository.report.DashboardSourceRepository;
import vn.ipoms.repository.report.DashboardSourceRepository.DashboardSourceQuery;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductReportRepository;
import vn.ipoms.repository.report.ReportRows;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.DesignIndexDefects;
import vn.ipoms.repository.report.ReportRows.DesignRevenue;
import vn.ipoms.repository.report.ReportRows.HeatFigures;
import vn.ipoms.repository.report.ReportRows.MonthDefects;
import vn.ipoms.repository.report.ReportRows.MonthOutput;
import vn.ipoms.repository.report.ReportRows.ProductFigures;
import vn.ipoms.repository.report.ReportRows.RxEye;
import vn.ipoms.repository.report.RxTechnicalReportRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.util.DateTimeUtils;

/** The Excel file of one dashboard figure (UC-DR-05): filters, the compared series and its source rows. */
@Component
@RequiredArgsConstructor
class DashboardExcelExport {

    /** Upper bound of source rows in one export (GBR-DR-08). */
    private static final int MAX_ROWS = 50_000;
    private static final List<Integer> HIGH_CYL_LIMITS = List.of(2, 3, 4);
    private static final List<String> DATA_HEADERS =
            List.of("Item", "Current", "Comparison", "Difference", "Change percent");
    private static final List<String> DETAIL_HEADERS = List.of("Date", "Order code", "JOB number", "Dealer code",
            "Product", "Eye", "SPH", "CYL", "Axis", "ADD", "Prism", "Blank code", "Index", "Base", "Diameter", "Brand",
            "Defect group", "Detection stage", "Disposition", "Amount");

    private final OverviewReportRepository overviewRepository;
    private final ProductReportRepository productRepository;
    private final BlankReportRepository blankRepository;
    private final RxTechnicalReportRepository rxRepository;
    private final DashboardSourceRepository sourceRepository;
    private final DashboardThresholds thresholds;
    private final ExcelExporter excelExporter;
    private final AuthEventRepository authEventRepository;

    /** The caller has checked that the user may see the figure. */
    byte[] export(DashboardMetric metric, DashboardExportFilter filter) {
        var current = values(metric, filter.getFrom(), filter.getTo(), filter);
        var query = sourceQuery(metric, filter, current.keySet());
        long sourceCount = sourceRepository.dashboardSourceCount(query);
        if (sourceCount > MAX_ROWS) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }

        var previous = values(metric, filter.getCompareFrom(), filter.getCompareTo(), filter);
        Set<String> items = exportedItems(current, previous, filter.getKey());
        if (sourceCount == 0 && !hasData(metric, items, current, previous)) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }

        List<List<Object>> data = items.stream()
                .map(item -> comparedRow(itemName(metric, filter, item),
                        current.getOrDefault(item, BigDecimal.ZERO), previous.getOrDefault(item, BigDecimal.ZERO)))
                .toList();
        List<List<Object>> details = sourceRepository.dashboardSources(query, MAX_ROWS, 0).stream()
                .map(row -> detailRow(DashboardSourceMapper.sourceRow(row, metric.isCommercial())))
                .toList();
        recordExport(metric, sourceCount);

        return excelExporter.export(List.of(
                new WorkbookSheet("Metadata", List.of("Field", "Value"), metadata(metric, filter)),
                new WorkbookSheet("Data", DATA_HEADERS, data),
                new WorkbookSheet("Details", DETAIL_HEADERS, details)));
    }

    /** The alert table shows only the groups above the threshold, so its details are limited to them. */
    private static DashboardSourceQuery sourceQuery(DashboardMetric metric, DashboardExportFilter filter,
            Set<String> currentItems) {
        return new DashboardSourceQuery(filter.getFrom(), filter.getTo(), filter.getLensGroup(), metric,
                filter.getKey(), filter.getAttribute(), filter.getHeatX(), filter.getHeatY(),
                metric == DashboardMetric.ALERT ? currentItems : null);
    }

    /** Items of either period, or only the selected one. */
    private static Set<String> exportedItems(Map<String, BigDecimal> current, Map<String, BigDecimal> previous,
            String selectedKey) {
        Set<String> items = new LinkedHashSet<>(current.keySet());
        items.addAll(previous.keySet());

        if (selectedKey != null && !selectedKey.isBlank()) {
            items.retainAll(Set.of(selectedKey));
        }

        return items;
    }

    /** UC-DR-05 Exc 2.1. A rate of 0 % is data; a count of 0 is not. */
    private static boolean hasData(DashboardMetric metric, Set<String> items, Map<String, BigDecimal> current,
            Map<String, BigDecimal> previous) {
        return items.stream().anyMatch(item -> metric.isRate()
                || current.getOrDefault(item, BigDecimal.ZERO).signum() != 0
                || previous.getOrDefault(item, BigDecimal.ZERO).signum() != 0);
    }

    private void recordExport(DashboardMetric metric, long sourceCount) {
        authEventRepository.save(AuthEvent.builder()
                .userId(currentUserId())
                .eventType(AuthEventType.EXPORT)
                .detail("Dashboard export: " + metric.getScreen().getCode() + "/" + metric.getCode()
                        + "; sourceRows=" + sourceCount)
                .build());
    }

    /**
     * The exported series: item label -> value of the period. No default branch, so a new figure cannot be forgotten.
     */
    private Map<String, BigDecimal> values(DashboardMetric metric, LocalDate from, LocalDate to,
            DashboardExportFilter filter) {
        String group = filter.getLensGroup();
        Supplier<List<BlankUsage>> blanks = () -> blankRepository.blankRows(from, to, group);
        Supplier<List<RxEye>> eyes = () -> rxRepository.rxRows(from, to, group);

        return switch (metric) {
            case LENSES -> single(metric, overviewRepository.produced(from, to, group));
            case REVENUE -> Map.of(metric.getCode(), overviewRepository.revenue(from, to, group));
            case PAIRS -> single(metric, overviewRepository.deliveredPairs(from, to, group));
            case WARRANTY -> single(metric, overviewRepository.warrantyCases(from, to, group));
            case WARRANTY_RESULT -> DashboardRules.series(overviewRepository.warrantyByResult(from, to, group),
                    ReportRows.NamedCount::key, ReportRows.NamedCount::count);
            case DEFECTS -> single(metric, overviewRepository.defectiveLenses(from, to, group));
            case DEFECT_GROUP -> DashboardRules.series(overviewRepository.defectGroups(from, to, group),
                    ReportRows.NamedCount::key, ReportRows.NamedCount::count);
            case DEFECT_MONTH -> rates(overviewRepository.monthlyDefects(from, to, group), MonthDefects::month,
                    MonthDefects::defects, MonthDefects::lenses);
            case DESIGN -> DashboardRules.sums(overviewRepository.revenueByDesign(from, to, group),
                    DesignRevenue::design, DesignRevenue::revenue);
            case MONTH -> DashboardRules.series(overviewRepository.outputByGroup(from, to, group),
                    row -> row.month() + "|" + row.lensGroup(), MonthOutput::count);
            case ALERT -> alerts(overviewRepository.designIndexDefects(from, to, group));

            case PRODUCT_ROW -> DashboardRules.sums(productRepository.productRows(from, to,
                    DashboardRules.normalizedAttribute(filter.getAttribute()), group), ProductFigures::value,
                    ProductFigures::sold);
            case HEAT_CELL -> rates(productRepository.heatRows(from, to,
                    DashboardRules.normalizedAttribute(filter.getHeatX()),
                    DashboardRules.normalizedAttribute(filter.getHeatY()), group), row -> row.x() + "|" + row.y(),
                    HeatFigures::defects, HeatFigures::lenses);

            case BLANKS -> single(metric, DashboardRules.total(blanks.get(), BlankUsage::used));
            case REMAKE -> single(metric, DashboardRules.total(blanks.get(), BlankUsage::remake));
            case INDEX_BASE -> DashboardRules.series(blanks.get(), row -> row.index() + "|"
                    + (row.base() == null ? "N/A" : row.base()), BlankUsage::used);
            case DIA -> DashboardRules.series(blanks.get(), DashboardRules::diaLabel, BlankUsage::used);
            case ADD -> DashboardRules.series(blanks.get(), DashboardRules::addLabel, BlankUsage::used);
            case BRAND -> DashboardRules.series(blanks.get(), BlankUsage::brand, BlankUsage::used);
            case FAMILY -> DashboardRules.series(blanks.get(), BlankUsage::family, BlankUsage::remake);

            case ORDERS -> single(metric, DashboardRules.orderCount(eyes.get(), eye -> true));
            case EYES -> single(metric, eyes.get().size());
            case INDEX -> DashboardRules.series(eyes.get(), RxEye::index, eye -> 1L);
            case POWER -> DashboardRules.series(eyes.get(), eye -> eye.index() + "|"
                    + DashboardRules.powerRange(eye.sph()), eye -> 1L);
            case CYL -> highCyl(eyes.get());
            case OVER_SPEC -> single(metric, DashboardRules.orderCount(eyes.get(), RxEye::overLimit));
            case SMART_THIN -> single(metric, DashboardRules.orderCount(eyes.get(), RxEye::smartThin));
            case SMART_THIN_OVER -> single(metric, DashboardRules.orderCount(eyes.get(), RxEye::smartThinOver));
            case MIRROR -> single(metric, DashboardRules.orderCount(eyes.get(), RxEye::mirrorCoating));
            case BLUE_RELAX_PHOTOCHROMIC ->
                    single(metric, DashboardRules.orderCount(eyes.get(), RxEye::blueRelaxPhotochromic));
            case POLARIZED -> single(metric, DashboardRules.orderCount(eyes.get(), RxEye::polarised));
            case PRISM -> wholeTile(metric, filter, eyes.get(), DashboardRules::hasPrism);
            case TINT -> wholeTile(metric, filter, eyes.get(), DashboardRules::hasTint);
            case PRISM_POWER -> countsByKey(DashboardRules.ordersBy(eyes.get(), DashboardRules::prismRange));
            case PRISM_BASE -> countsByKey(DashboardRules.prismBases(eyes.get()));
            case TINT_TYPE -> countsByKey(DashboardRules.ordersBy(eyes.get(), RxEye::tintType));
            case TINT_DENSITY -> countsByKey(DashboardRules.ordersBy(eyes.get(), DashboardRules::tintDensityLabel));
        };
    }

    private Map<String, BigDecimal> alerts(List<DesignIndexDefects> rows) {
        var limits = thresholds.read();
        return DashboardRules.series(rows.stream().filter(row -> DashboardRules.reachesAlert(row, limits)).toList(),
                row -> row.design() + "|" + row.index(), DesignIndexDefects::defects);
    }

    /**
     * The prism and tint tiles have no items: their items are exported by the figure of the table (power, base,
     * type...).
     */
    private static Map<String,
            BigDecimal> wholeTile(DashboardMetric metric, DashboardExportFilter filter, List<RxEye> eyes,
            Predicate<RxEye> condition) {
        if (filter.getKey() != null && !filter.getKey().isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        return single(metric, DashboardRules.orderCount(eyes, condition));
    }

    private static Map<String, BigDecimal> highCyl(List<RxEye> eyes) {
        Map<String, BigDecimal> series = new LinkedHashMap<>();
        for (RxEye eye : eyes) {
            for (int limit : HIGH_CYL_LIMITS) {
                if (DashboardRules.beyondCyl(eye, limit)) {
                    series.merge(eye.index() + "|" + limit, BigDecimal.ONE, BigDecimal::add);
                }
            }
        }

        return series;
    }

    private static Map<String, BigDecimal> single(DashboardMetric metric, long value) {
        return Map.of(metric.getCode(), BigDecimal.valueOf(value));
    }

    /** Prism and tint counts; the file lists them in hash order of the key, which exports have always had. */
    private static Map<String, BigDecimal> countsByKey(List<NamedCount> rows) {
        return rows.stream().collect(Collectors.toMap(NamedCount::key, row -> BigDecimal.valueOf(row.count())));
    }

    /** Defect rate (%) per label; labels below the minimum sample are left out, as on the screen (GBR-DR-04). */
    private <T> Map<String, BigDecimal> rates(List<T> rows, Function<T, String> label, Function<T, Long> defects,
            Function<T, Long> lenses) {
        BigDecimal minSample = BigDecimal.valueOf(thresholds.read().minSample());
        var counts = DashboardRules.series(rows, label, defects);
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        DashboardRules.series(rows, label, lenses).forEach((item, sample) -> {
            if (sample.signum() > 0 && sample.compareTo(minSample) >= 0) {
                rates.put(item, counts.get(item).multiply(BigDecimal.valueOf(100))
                        .divide(sample, 2, RoundingMode.HALF_UP));
            }
        });

        return rates;
    }

    // ---- Sheets

    private static List<List<Object>> metadata(DashboardMetric metric, DashboardExportFilter filter) {
        return List.of(
                List.of("Screen", metric.getScreen().getCode()),
                List.of("Selection", filter.getMetric()),
                List.of("Exported by", SecurityUtils.getCurrentUsername().orElse(String.valueOf(currentUserId()))),
                List.of("Exported at", DateTimeUtils.now()),
                List.of("Period from", filter.getFrom()),
                List.of("Period to", filter.getTo()),
                List.of("Comparison from", filter.getCompareFrom()),
                List.of("Comparison to", filter.getCompareTo()),
                List.of("Lens group", filter.getLensGroup() == null ? "ALL" : filter.getLensGroup()),
                List.of("Selected key", filter.getKey() == null ? "" : filter.getKey()),
                List.of("Attribute", filter.getAttribute()),
                List.of("Heat X", filter.getHeatX()),
                List.of("Heat Y", filter.getHeatY()));
    }

    /** Name of an item in the file. Only the product analytics rename one: a lens type is shown as its lens group. */
    private static String itemName(DashboardMetric metric, DashboardExportFilter filter, String label) {
        if (metric == DashboardMetric.PRODUCT_ROW) {
            return attributeValueName(filter.getAttribute(), label);
        }

        if (metric == DashboardMetric.HEAT_CELL) {
            String[] values = label.split("\\|", 2);
            return attributeValueName(filter.getHeatX(), values[0]) + "|"
                    + attributeValueName(filter.getHeatY(), values[1]);
        }

        return label;
    }

    private static String attributeValueName(String attribute, String value) {
        return "LENS_TYPE".equals(DashboardRules.normalizedAttribute(attribute)) ? LensGroup.displayNameOf(value)
                : value;
    }

    private static List<Object> comparedRow(String label, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current.subtract(previous);
        BigDecimal percent = previous.signum() == 0 ? null
                : difference.multiply(BigDecimal.valueOf(100)).divide(previous.abs(), 2, RoundingMode.HALF_UP);

        return Arrays.asList(label, current, previous, difference, percent);
    }

    private static List<Object> detailRow(DashboardResponses.SourceRow row) {
        return Arrays.asList(row.date(), row.orderCode(), row.jobNo(), row.dealerCode(), row.product(), row.eye(),
                row.sph(), row.cyl(), row.axis(), row.add(), row.prism(), row.blankCode(), row.index(), row.base(),
                row.dia(), row.brand(), row.defectGroup(), row.detectionStage(), row.disposition(), row.amount());
    }

    private static Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
