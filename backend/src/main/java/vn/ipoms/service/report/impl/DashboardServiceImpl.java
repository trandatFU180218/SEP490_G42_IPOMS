package vn.ipoms.service.report.impl;

import static vn.ipoms.service.report.impl.DashboardRules.beyondCyl;
import static vn.ipoms.service.report.impl.DashboardRules.normalizedAttribute;
import static vn.ipoms.service.report.impl.DashboardRules.orderCount;
import static vn.ipoms.service.report.impl.DashboardRules.ordersBy;
import static vn.ipoms.service.report.impl.DashboardRules.powerRange;
import static vn.ipoms.service.report.impl.DashboardRules.prismBases;
import static vn.ipoms.service.report.impl.DashboardRules.reachesAlert;
import static vn.ipoms.service.report.impl.DashboardRules.series;
import static vn.ipoms.service.report.impl.DashboardRules.total;
import static vn.ipoms.service.report.impl.DashboardSourceMapper.sourceRow;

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
        boolean hideCommercial = hideCommercialData();
        String group = filter.getLensGroup();
        var tiles = new DashboardResponses.Tiles(
                comparedCount(filter, (from, to) -> overviewRepository.produced(from, to, group)),
                hideCommercial ? new Compared(null, null)
                : compared(filter, (from, to) -> overviewRepository.revenue(from, to, group)),
                comparedCount(filter, (from, to) -> overviewRepository.deliveredPairs(from, to, group)),
                comparedCount(filter, (from, to) -> overviewRepository.warrantyCases(from, to, group)),
                comparedCount(filter, (from, to) -> overviewRepository.defectiveLenses(from, to, group)));
        var warranty = named(overviewRepository.warrantyByResult(filter.getFrom(), filter.getTo(), group));
        var trend = overviewRepository.monthlyDefects(filter.getFrom(), filter.getTo(), group).stream()
                .map(row -> new DashboardResponses.MonthDefect(row.month(), row.lenses(), row.defects())).toList();
        var groups = named(overviewRepository.defectGroups(filter.getFrom(), filter.getTo(), group));
        var revenue = hideCommercial ? List.<DashboardResponses.DesignRevenue>of()
                : overviewRepository.revenueByDesign(filter.getFrom(), filter.getTo(), group).stream()
                        .map(row -> new DashboardResponses.DesignRevenue(row.design(), row.revenue())).toList();
        var alerts = overviewRepository.designIndexDefects(filter.getFrom(), filter.getTo(), group).stream()
                .filter(row -> reachesAlert(row, meta.thresholds()))
                .map(row -> new DashboardResponses.Alert(row.design(), row.index(), row.lenses(), row.defects()))
                .toList();

        return new DashboardResponses.Overview(meta, tiles, warranty, trend, outputByMonth(filter), groups, revenue,
                alerts);
    }

    /** One row per month with a column per lens group, 0 for a group without output. */
    private List<Map<String, Object>> outputByMonth(DashboardFilter filter) {
        Map<String, Map<String, Object>> months = new LinkedHashMap<>();
        for (var row : overviewRepository.outputByGroup(filter.getFrom(), filter.getTo(), filter.getLensGroup())) {
            months.computeIfAbsent(row.month(), month -> {
                Map<String, Object> columns = new LinkedHashMap<>();
                columns.put("month", month);

                for (LensGroup lensGroup : LensGroup.values()) {
                    columns.put(lensGroup.name(), 0L);
                }

                return columns;
            }).put(row.lensGroup(), row.count());
        }

        return new ArrayList<>(months.values());
    }

    // ---- Products (UC-DR-02)

    @Override
    public DashboardResponses.Products products(DashboardFilter filter) {
        boolean hideCommercial = hideCommercialData();
        String attribute = normalizedAttribute(filter.getAttribute());
        String group = filter.getLensGroup();
        Map<String, BigDecimal> soldBefore = productRepository.productRows(filter.getCompareFrom(),
                filter.getCompareTo(), attribute, group)
                .stream().collect(Collectors.toMap(ProductFigures::value, ProductFigures::sold, (a, b) -> a));
        var rows = productRepository.productRows(filter.getFrom(), filter.getTo(), attribute, group).stream()
                .map(row -> new DashboardResponses.ProductRow(row.value(),
                        new Compared(row.sold(), soldBefore.getOrDefault(row.value(), BigDecimal.ZERO)),
                        hideCommercial ? null : row.revenue(), row.pairs(), row.lenses(), row.defects(),
                        row.warrantyCases()))
                .toList();
        String x = normalizedAttribute(filter.getHeatX());
        String y = normalizedAttribute(filter.getHeatY());
        var cells = productRepository.heatRows(filter.getFrom(), filter.getTo(), x, y, group).stream()
                .map(row -> new DashboardResponses.HeatCell(row.x(), row.y(), row.lenses(), row.defects())).toList();
        var heat = new DashboardResponses.Heat(x, y,
                cells.stream().map(DashboardResponses.HeatCell::x).distinct().toList(),
                cells.stream().map(DashboardResponses.HeatCell::y).distinct().toList(), cells);

        return new DashboardResponses.Products(meta(filter), attribute, rows, heat);
    }

    // ---- Blanks (UC-DR-03)

    @Override
    public DashboardResponses.Blanks blanks(DashboardFilter filter) {
        var current = blankRepository.blankRows(filter.getFrom(), filter.getTo(), filter.getLensGroup());
        var previous = blankRepository.blankRows(filter.getCompareFrom(), filter.getCompareTo(), filter.getLensGroup());
        Map<String, DashboardResponses.IndexBase> indexBase = new LinkedHashMap<>();
        Map<String, DashboardResponses.BlankLoss> lossByFamily = new LinkedHashMap<>();

        for (var row : current) {
            if (row.base() != null) {
                indexBase.merge(row.index() + "|" + row.base(),
                        new DashboardResponses.IndexBase(row.index(), row.base(), row.used()),
                        (a, b) -> new DashboardResponses.IndexBase(a.index(), a.base(), a.count() + b.count()));
            }

            lossByFamily.merge(row.family(), new DashboardResponses.BlankLoss(row.family(), row.used(), row.remake()),
                    (a, b) -> new DashboardResponses.BlankLoss(a.family(), a.used() + b.used(), a.remake()
                    + b.remake()));
        }

        var tiles = new DashboardResponses.BlankTiles(
                compared(total(current, BlankUsage::used), total(previous, BlankUsage::used)),
                compared(total(current, BlankUsage::remake), total(previous, BlankUsage::remake)));
        return new DashboardResponses.Blanks(meta(filter), blankRepository.firstBlankDate(), tiles,
                new ArrayList<>(indexBase.values()), blanksUsedBy(current, DashboardRules::diaLabel),
                blanksUsedBy(current, DashboardRules::addLabel), blanksUsedBy(current, BlankUsage::brand),
                new ArrayList<>(lossByFamily.values()));
    }

    private static List<NamedCount> blanksUsedBy(List<BlankUsage> rows, Function<BlankUsage, String> label) {
        return series(rows, label, BlankUsage::used).entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey(), entry.getKey(), entry.getValue().longValue())).toList();
    }

    // ---- RX technical (UC-DR-04, GBR-DR-07): power and CYL count eyes, everything else counts orders

    @Override
    public DashboardResponses.RxTechnical rxTechnical(DashboardFilter filter) {
        var current = rxRepository.rxRows(filter.getFrom(), filter.getTo(), filter.getLensGroup());
        var previous = rxRepository.rxRows(filter.getCompareFrom(), filter.getCompareTo(), filter.getLensGroup());
        Function<Predicate<RxEye>, Compared> orders = condition ->
                compared(orderCount(current, condition), orderCount(previous, condition));
        Map<String, List<RxEye>> byIndex = current.stream().collect(Collectors.groupingBy(RxEye::index));
        var power = byIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.PowerByIndex(entry.getKey(), entry.getValue().size(),
                        eyesByPower(entry.getValue()))).toList();
        var cyl = byIndex.entrySet().stream()
                .map(entry -> new DashboardResponses.HighCyl(entry.getKey(), entry.getValue().size(),
                        eyesBeyondCyl(entry.getValue(), 2), eyesBeyondCyl(entry.getValue(), 3),
                        eyesBeyondCyl(entry.getValue(), 4))).toList();
        var specialCoatings = List.of(
                new DashboardResponses.SpecialCoating("MIRROR", "Mirror coating", orders.apply(RxEye::mirrorCoating)),
                new DashboardResponses.SpecialCoating("BLUE_RELAX_PHOTOCHROMIC", "Blue Relax on photochromic",
                        orders.apply(RxEye::blueRelaxPhotochromic)),
                new DashboardResponses.SpecialCoating("POLARIZED", "Polarised", orders.apply(RxEye::polarised)));

        return new DashboardResponses.RxTechnical(meta(filter), orders.apply(eye -> true),
                compared(current.size(), previous.size()), power, cyl,
                new DashboardResponses.ComparedPair(orders.apply(RxEye::overLimit),
                        orders.apply(eye -> eye.overLimit() && eye.overSpecCharged())),
                new DashboardResponses.SmartThin(orders.apply(RxEye::smartThin), orders.apply(RxEye::smartThinOver)),
                new DashboardResponses.Prism(orders.apply(DashboardRules::hasPrism),
                        ordersBy(current, DashboardRules::prismRange), prismBases(current)),
                new DashboardResponses.Tint(orders.apply(DashboardRules::hasTint), ordersBy(current, RxEye::tintType),
                        ordersBy(current, DashboardRules::tintDensityLabel)),
                specialCoatings);
    }

    private static Map<String, Long> eyesByPower(List<RxEye> eyes) {
        Map<String, Long> ranges = new LinkedHashMap<>();
        for (String range : POWER_RANGES) {
            ranges.put(range, 0L);
        }

        for (RxEye eye : eyes) {
            ranges.merge(powerRange(eye.sph()), 1L, Long::sum);
        }

        return ranges;
    }

    private static long eyesBeyondCyl(List<RxEye> eyes, int limit) {
        return eyes.stream().filter(eye -> beyondCyl(eye, limit)).count();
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
                .map(row -> sourceRow(row, showAmount)).toList();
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
