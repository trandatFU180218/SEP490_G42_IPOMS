package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.Compared;
import vn.ipoms.dto.response.report.DashboardResponses.NamedCount;
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.entity.enums.LensGroup;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.report.BlankReportRepository;
import vn.ipoms.repository.report.DashboardSourceRepository;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductReportRepository;
import vn.ipoms.repository.report.ReportRows;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.ProductFigures;
import vn.ipoms.repository.report.ReportRows.RxEye;
import vn.ipoms.repository.report.RxTechnicalReportRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.report.DashboardService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private static final List<String> POWER_RANGES = List.of("MYOPIA_LIGHT", "MYOPIA_MODERATE", "MYOPIA_HIGH",
            "MYOPIA_VERY_HIGH", "HYPEROPIA", "HYPEROPIA_HIGH");

    private final OverviewReportRepository overviewRepository;
    private final ProductReportRepository productRepository;
    private final BlankReportRepository blankRepository;
    private final RxTechnicalReportRepository rxRepository;
    private final DashboardSourceRepository sourceRepository;
    private final DashboardThresholds thresholds;
    private final DashboardExcelExport excelExport;

    // ---- Overview (UC-DR-01)

    @Override
    public DashboardResponses.Overview overview(DashboardFilter filter) {
        var meta = meta(filter);
        LocalDate from = filter.getFrom();
        LocalDate to = filter.getTo();
        String group = filter.getLensGroup();

        return new DashboardResponses.Overview(meta, overviewTiles(filter),
                named(overviewRepository.warrantyByResult(from, to, group)),
                defectTrend(filter),
                outputByMonth(filter),
                named(overviewRepository.defectGroups(from, to, group)),
                revenueByDesign(filter),
                alerts(filter, meta.thresholds()));
    }

    private DashboardResponses.Tiles overviewTiles(DashboardFilter filter) {
        String group = filter.getLensGroup();
        Compared revenue = hideCommercialData() ? new Compared(null, null)
                : compared(filter, (from, to) -> overviewRepository.revenue(from, to, group));

        return new DashboardResponses.Tiles(
                comparedCount(filter, (from, to) -> overviewRepository.produced(from, to, group)),
                revenue,
                comparedCount(filter, (from, to) -> overviewRepository.deliveredPairs(from, to, group)),
                comparedCount(filter, (from, to) -> overviewRepository.warrantyCases(from, to, group)),
                comparedCount(filter, (from, to) -> overviewRepository.defectiveLenses(from, to, group)));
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
            months.computeIfAbsent(row.month(), DashboardServiceImpl::emptyMonth).put(row.lensGroup(), row.count());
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
        if (hideCommercialData()) {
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

    // ---- Products (UC-DR-02)

    @Override
    public DashboardResponses.Products products(DashboardFilter filter) {
        String attribute = DashboardRules.normalizedAttribute(filter.getAttribute());

        return new DashboardResponses.Products(meta(filter), attribute, productRows(filter, attribute), heat(filter));
    }

    private List<DashboardResponses.ProductRow> productRows(DashboardFilter filter, String attribute) {
        String group = filter.getLensGroup();
        boolean hideCommercial = hideCommercialData();
        Map<String, BigDecimal> soldBefore = productRepository
                .productRows(filter.getCompareFrom(), filter.getCompareTo(), attribute, group).stream()
                .collect(Collectors.toMap(ProductFigures::value, ProductFigures::sold, (first, second) -> first));

        return productRepository.productRows(filter.getFrom(), filter.getTo(), attribute, group).stream()
                .map(row -> new DashboardResponses.ProductRow(row.value(),
                        new Compared(row.sold(), soldBefore.getOrDefault(row.value(), BigDecimal.ZERO)),
                        hideCommercial ? null : row.revenue(), row.pairs(), row.lenses(), row.defects(),
                        row.warrantyCases()))
                .toList();
    }

    private DashboardResponses.Heat heat(DashboardFilter filter) {
        String x = DashboardRules.normalizedAttribute(filter.getHeatX());
        String y = DashboardRules.normalizedAttribute(filter.getHeatY());
        var cells = productRepository.heatRows(filter.getFrom(), filter.getTo(), x, y, filter.getLensGroup()).stream()
                .map(row -> new DashboardResponses.HeatCell(row.x(), row.y(), row.lenses(), row.defects()))
                .toList();
        List<String> xValues = cells.stream().map(DashboardResponses.HeatCell::x).distinct().toList();
        List<String> yValues = cells.stream().map(DashboardResponses.HeatCell::y).distinct().toList();

        return new DashboardResponses.Heat(x, y, xValues, yValues, cells);
    }

    // ---- Blanks (UC-DR-03)

    @Override
    public DashboardResponses.Blanks blanks(DashboardFilter filter) {
        String group = filter.getLensGroup();
        var current = blankRepository.blankRows(filter.getFrom(), filter.getTo(), group);
        var previous = blankRepository.blankRows(filter.getCompareFrom(), filter.getCompareTo(), group);

        return new DashboardResponses.Blanks(meta(filter), blankRepository.firstBlankDate(),
                blankTiles(current, previous),
                usedByIndexAndBase(current),
                blanksUsedBy(current, DashboardRules::diaLabel),
                blanksUsedBy(current, DashboardRules::addLabel),
                blanksUsedBy(current, BlankUsage::brand),
                lossByFamily(current));
    }

    private static DashboardResponses.BlankTiles blankTiles(List<BlankUsage> current, List<BlankUsage> previous) {
        Compared used = compared(DashboardRules.total(current, BlankUsage::used),
                DashboardRules.total(previous, BlankUsage::used));
        Compared remake = compared(DashboardRules.total(current, BlankUsage::remake),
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

    // ---- RX technical (UC-DR-04, GBR-DR-07): power and CYL count eyes, everything else counts orders

    @Override
    public DashboardResponses.RxTechnical rxTechnical(DashboardFilter filter) {
        String group = filter.getLensGroup();
        var eyes = new RxPeriods(rxRepository.rxRows(filter.getFrom(), filter.getTo(), group),
                rxRepository.rxRows(filter.getCompareFrom(), filter.getCompareTo(), group));
        Map<String, List<RxEye>> eyesByIndex = eyes.current().stream().collect(Collectors.groupingBy(RxEye::index));

        return new DashboardResponses.RxTechnical(meta(filter),
                eyes.orders(eye -> true),
                compared(eyes.current().size(), eyes.previous().size()),
                powerByIndex(eyesByIndex),
                highCylByIndex(eyesByIndex),
                overSpec(eyes),
                new DashboardResponses.SmartThin(eyes.orders(RxEye::smartThin), eyes.orders(RxEye::smartThinOver)),
                prism(eyes),
                tint(eyes),
                specialCoatings(eyes));
    }

    /** The eyes of the period and of the comparison period. */
    private record RxPeriods(List<RxEye> current, List<RxEye> previous) {

        /** Orders with an eye that meets the condition, in both periods. */
        Compared orders(Predicate<RxEye> condition) {
            return compared(DashboardRules.orderCount(current, condition),
                    DashboardRules.orderCount(previous, condition));
        }
    }

    private static List<DashboardResponses.PowerByIndex> powerByIndex(Map<String, List<RxEye>> eyesByIndex) {
        return eyesByIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.PowerByIndex(entry.getKey(), entry.getValue().size(),
                        eyesByPower(entry.getValue())))
                .toList();
    }

    private static List<DashboardResponses.HighCyl> highCylByIndex(Map<String, List<RxEye>> eyesByIndex) {
        return eyesByIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.HighCyl(entry.getKey(), entry.getValue().size(),
                        eyesBeyondCyl(entry.getValue(), 2),
                        eyesBeyondCyl(entry.getValue(), 3),
                        eyesBeyondCyl(entry.getValue(), 4)))
                .toList();
    }

    private static DashboardResponses.ComparedPair overSpec(RxPeriods eyes) {
        return new DashboardResponses.ComparedPair(eyes.orders(RxEye::overLimit),
                eyes.orders(eye -> eye.overLimit() && eye.overSpecCharged()));
    }

    private static DashboardResponses.Prism prism(RxPeriods eyes) {
        return new DashboardResponses.Prism(eyes.orders(DashboardRules::hasPrism),
                DashboardRules.ordersBy(eyes.current(), DashboardRules::prismRange),
                DashboardRules.prismBases(eyes.current()));
    }

    private static DashboardResponses.Tint tint(RxPeriods eyes) {
        return new DashboardResponses.Tint(eyes.orders(DashboardRules::hasTint),
                DashboardRules.ordersBy(eyes.current(), RxEye::tintType),
                DashboardRules.ordersBy(eyes.current(), DashboardRules::tintDensityLabel));
    }

    private static List<DashboardResponses.SpecialCoating> specialCoatings(RxPeriods eyes) {
        return List.of(
                new DashboardResponses.SpecialCoating("MIRROR", "Mirror coating", eyes.orders(RxEye::mirrorCoating)),
                new DashboardResponses.SpecialCoating("BLUE_RELAX_PHOTOCHROMIC", "Blue Relax on photochromic",
                        eyes.orders(RxEye::blueRelaxPhotochromic)),
                new DashboardResponses.SpecialCoating("POLARIZED", "Polarised", eyes.orders(RxEye::polarised)));
    }

    private static Map<String, Long> eyesByPower(List<RxEye> eyes) {
        Map<String, Long> ranges = new LinkedHashMap<>();
        for (String range : POWER_RANGES) {
            ranges.put(range, 0L);
        }

        for (RxEye eye : eyes) {
            ranges.merge(DashboardRules.powerRange(eye.sph()), 1L, Long::sum);
        }

        return ranges;
    }

    private static long eyesBeyondCyl(List<RxEye> eyes, int limit) {
        return eyes.stream().filter(eye -> DashboardRules.beyondCyl(eye, limit)).count();
    }

    // ---- Source rows behind a figure

    @Override
    public PageResponse<DashboardResponses.SourceRow> sources(DashboardSourceFilter filter, Pageable pageable) {
        DashboardMetric metric = permittedMetric(filter.getScreen(), filter.getMetric());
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

    /** The figure named in the request, when the screen exists, the user may open it and it has that figure. */
    private static DashboardMetric permittedMetric(String screenCode, String metricCode) {
        var screen = DashboardMetric.Screen.of(screenCode).orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
        if (!SecurityUtils.hasAuthority(screen.getPermission())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return DashboardMetric.of(screen, metricCode).orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
    }

    // ---- Excel (UC-DR-05)

    @Override
    @Transactional
    public byte[] export(String screen, DashboardExportFilter filter) {
        DashboardMetric metric = permittedMetric(screen, filter.getMetric());
        if (metric.isCommercial() && hideCommercialData()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return excelExport.export(metric, filter);
    }

    // ---- Shared by the screens

    private DashboardResponses.Meta meta(DashboardFilter filter) {
        boolean comparisonHasData = overviewRepository.produced(filter.getCompareFrom(), filter.getCompareTo(),
                filter.getLensGroup()) > 0
                || overviewRepository.revenue(filter.getCompareFrom(), filter.getCompareTo(), filter.getLensGroup())
                .signum() > 0;
        return new DashboardResponses.Meta(new DashboardResponses.Period(filter.getFrom(), filter.getTo()),
                new DashboardResponses.Period(filter.getCompareFrom(), filter.getCompareTo()), comparisonHasData,
                thresholds.read());
    }

    private static Compared comparedCount(DashboardFilter filter, BiFunction<LocalDate, LocalDate, Long> figure) {
        return compared(filter, (from, to) -> BigDecimal.valueOf(figure.apply(from, to)));
    }

    private static Compared compared(DashboardFilter filter, BiFunction<LocalDate, LocalDate, BigDecimal> figure) {
        return new Compared(figure.apply(filter.getFrom(), filter.getTo()),
                figure.apply(filter.getCompareFrom(), filter.getCompareTo()));
    }

    private static Compared compared(long current, long previous) {
        return new Compared(BigDecimal.valueOf(current), BigDecimal.valueOf(previous));
    }

    private static List<NamedCount> named(List<ReportRows.NamedCount> rows) {
        return rows.stream().map(row -> new NamedCount(row.key(), row.name(), row.count())).toList();
    }

    /** GBR-LL-24: the Lab Leader sees the quality figures without revenue and prices. */
    private static boolean hideCommercialData() {
        return SecurityUtils.hasRole("LAB_LEADER") && !SecurityUtils.hasRole("DIRECTOR");
    }
}
