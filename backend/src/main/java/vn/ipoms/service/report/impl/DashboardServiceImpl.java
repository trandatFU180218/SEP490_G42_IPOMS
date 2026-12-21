package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.infrastructure.excel.ExcelExporter.WorkbookSheet;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.report.BlankReportRepository;
import vn.ipoms.repository.report.DashboardSourceRepository;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductReportRepository;
import vn.ipoms.repository.report.ReportRows;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.DesignIndexDefects;
import vn.ipoms.repository.report.ReportRows.HeatFigures;
import vn.ipoms.repository.report.ReportRows.MonthDefects;
import vn.ipoms.repository.report.ReportRows.ProductFigures;
import vn.ipoms.repository.report.ReportRows.RxEye;
import vn.ipoms.repository.report.ReportRows.SourceLens;
import vn.ipoms.repository.report.RxTechnicalReportRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.report.DashboardService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    /** Upper bound of source rows in one export (GBR-DR-08). */
    private static final int MAX_EXPORT_ROWS = 50_000;
    private static final Set<String> ATTRIBUTES =
            Set.of("LENS_TYPE", "DESIGN", "INDEX", "MATERIAL", "COLOR", "FEATURE", "COATING");
    private static final List<String> POWER_RANGES = List.of("MYOPIA_LIGHT", "MYOPIA_MODERATE", "MYOPIA_HIGH",
            "MYOPIA_VERY_HIGH", "HYPEROPIA", "HYPEROPIA_HIGH");
    private static final List<Integer> HIGH_CYL_LIMITS = List.of(2, 3, 4);

    private final OverviewReportRepository overviewRepository;
    private final ProductReportRepository productRepository;
    private final BlankReportRepository blankRepository;
    private final RxTechnicalReportRepository rxRepository;
    private final DashboardSourceRepository sourceRepository;
    private final SystemParameterRepository parameterRepository;
    private final ExcelExporter excelExporter;
    private final AuthEventRepository authEventRepository;

    // ---- Overview (UC-DR-01)

    @Override
    public DashboardResponses.Overview overview(DashboardFilter f) {
        var meta = meta(f);
        boolean hideCommercial = hideCommercialData();
        String group = f.getLensGroup();
        var tiles = new DashboardResponses.Tiles(
                comparedCount(f, (from, to) -> overviewRepository.produced(from, to, group)),
                hideCommercial ? new Compared(null, null) : compared(f, (from, to) -> overviewRepository.revenue(from, to, group)),
                comparedCount(f, (from, to) -> overviewRepository.deliveredPairs(from, to, group)),
                comparedCount(f, (from, to) -> overviewRepository.warrantyCases(from, to, group)),
                comparedCount(f, (from, to) -> overviewRepository.defectiveLenses(from, to, group)));
        var warranty = named(overviewRepository.warrantyByResult(f.getFrom(), f.getTo(), group));
        var trend = overviewRepository.monthlyDefects(f.getFrom(), f.getTo(), group).stream()
                .map(row -> new DashboardResponses.MonthDefect(row.month(), row.lenses(), row.defects())).toList();
        var groups = named(overviewRepository.defectGroups(f.getFrom(), f.getTo(), group));
        var revenue = hideCommercial ? List.<DashboardResponses.DesignRevenue>of()
                : overviewRepository.revenueByDesign(f.getFrom(), f.getTo(), group).stream()
                        .map(row -> new DashboardResponses.DesignRevenue(row.design(), row.revenue())).toList();
        var alerts = overviewRepository.designIndexDefects(f.getFrom(), f.getTo(), group).stream()
                .filter(row -> reachesAlert(row, meta.thresholds()))
                .map(row -> new DashboardResponses.Alert(row.design(), row.index(), row.lenses(), row.defects())).toList();
        return new DashboardResponses.Overview(meta, tiles, warranty, trend, outputByMonth(f), groups, revenue, alerts);
    }

    /** One row per month with a column per lens group, 0 for a group without output. */
    private List<Map<String, Object>> outputByMonth(DashboardFilter f) {
        Map<String, Map<String, Object>> months = new LinkedHashMap<>();
        for (var row : overviewRepository.outputByGroup(f.getFrom(), f.getTo(), f.getLensGroup())) {
            months.computeIfAbsent(row.month(), month -> {
                Map<String, Object> columns = new LinkedHashMap<>();
                columns.put("month", month);
                columns.put("FF_PRO", 0L);
                columns.put("SV", 0L);
                columns.put("BF", 0L);
                return columns;
            }).put(row.lensGroup(), row.count());
        }
        return new ArrayList<>(months.values());
    }

    /** GBR-DR-04: enough lenses and a defect rate at or above the alert threshold. */
    private static boolean reachesAlert(DesignIndexDefects row, DashboardResponses.Thresholds thresholds) {
        return row.lenses() > 0 && row.lenses() >= thresholds.alertMinLenses()
                && BigDecimal.valueOf(row.defects()).multiply(BigDecimal.valueOf(100))
                        .compareTo(thresholds.alertPercent().multiply(BigDecimal.valueOf(row.lenses()))) >= 0;
    }

    // ---- Products (UC-DR-02)

    @Override
    public DashboardResponses.Products products(DashboardFilter f) {
        boolean hideCommercial = hideCommercialData();
        String attribute = normalizedAttribute(f.getAttribute());
        String group = f.getLensGroup();
        Map<String, BigDecimal> soldBefore = productRepository.productRows(f.getCompareFrom(), f.getCompareTo(), attribute, group)
                .stream().collect(Collectors.toMap(ProductFigures::value, ProductFigures::sold, (a, b) -> a));
        var rows = productRepository.productRows(f.getFrom(), f.getTo(), attribute, group).stream()
                .map(row -> new DashboardResponses.ProductRow(row.value(),
                        new Compared(row.sold(), soldBefore.getOrDefault(row.value(), BigDecimal.ZERO)),
                        hideCommercial ? null : row.revenue(), row.pairs(), row.lenses(), row.defects(), row.warrantyCases()))
                .toList();
        String x = normalizedAttribute(f.getHeatX());
        String y = normalizedAttribute(f.getHeatY());
        var cells = productRepository.heatRows(f.getFrom(), f.getTo(), x, y, group).stream()
                .map(row -> new DashboardResponses.HeatCell(row.x(), row.y(), row.lenses(), row.defects())).toList();
        var heat = new DashboardResponses.Heat(x, y,
                cells.stream().map(DashboardResponses.HeatCell::x).distinct().toList(),
                cells.stream().map(DashboardResponses.HeatCell::y).distinct().toList(), cells);
        return new DashboardResponses.Products(meta(f), attribute, rows, heat);
    }

    // ---- Blanks (UC-DR-03)

    @Override
    public DashboardResponses.Blanks blanks(DashboardFilter f) {
        var current = blankRepository.blankRows(f.getFrom(), f.getTo(), f.getLensGroup());
        var previous = blankRepository.blankRows(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup());
        Map<String, DashboardResponses.IndexBase> indexBase = new LinkedHashMap<>();
        Map<String, DashboardResponses.BlankLoss> lossByFamily = new LinkedHashMap<>();
        for (var row : current) {
            if (row.base() != null) {
                indexBase.merge(row.index() + "|" + row.base(),
                        new DashboardResponses.IndexBase(row.index(), row.base(), row.used()),
                        (a, b) -> new DashboardResponses.IndexBase(a.index(), a.base(), a.count() + b.count()));
            }
            lossByFamily.merge(row.family(), new DashboardResponses.BlankLoss(row.family(), row.used(), row.remake()),
                    (a, b) -> new DashboardResponses.BlankLoss(a.family(), a.used() + b.used(), a.remake() + b.remake()));
        }
        var tiles = new DashboardResponses.BlankTiles(
                compared(total(current, BlankUsage::used), total(previous, BlankUsage::used)),
                compared(total(current, BlankUsage::remake), total(previous, BlankUsage::remake)));
        return new DashboardResponses.Blanks(meta(f), blankRepository.firstBlankDate(), tiles, new ArrayList<>(indexBase.values()),
                blanksUsedBy(current, DashboardServiceImpl::diaLabel), blanksUsedBy(current, DashboardServiceImpl::addLabel),
                blanksUsedBy(current, BlankUsage::brand), new ArrayList<>(lossByFamily.values()));
    }

    private static long total(List<BlankUsage> rows, Function<BlankUsage, Long> measure) {
        return rows.stream().mapToLong(measure::apply).sum();
    }

    private static List<NamedCount> blanksUsedBy(List<BlankUsage> rows, Function<BlankUsage, String> label) {
        return series(rows, label, BlankUsage::used).entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey(), entry.getKey(), entry.getValue().longValue())).toList();
    }

    private static String diaLabel(BlankUsage row) {
        return row.dia() == null ? "N/A" : row.dia().toString();
    }

    /** A blank without ADD is an SV blank; the source list uses the same name. */
    private static String addLabel(BlankUsage row) {
        return row.addPower() == null ? "SV" : row.addPower();
    }

    // ---- RX technical (UC-DR-04, GBR-DR-07): power and CYL count eyes, everything else counts orders

    @Override
    public DashboardResponses.RxTechnical rxTechnical(DashboardFilter f) {
        var current = rxRepository.rxRows(f.getFrom(), f.getTo(), f.getLensGroup());
        var previous = rxRepository.rxRows(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup());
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
        // PENDING GBR-DR-07: the catalog has no service for polarised lenses yet, so that group is not returned.
        var specialCoatings = List.of(
                new DashboardResponses.SpecialCoating("MIRROR", "Mirror coating", orders.apply(RxEye::mirrorCoating)),
                new DashboardResponses.SpecialCoating("BLUE_RELAX_PHOTOCHROMIC", "Blue Relax on photochromic",
                        orders.apply(RxEye::blueRelaxPhotochromic)));
        return new DashboardResponses.RxTechnical(meta(f), orders.apply(eye -> true),
                compared(current.size(), previous.size()), power, cyl,
                new DashboardResponses.ComparedPair(orders.apply(RxEye::overLimit),
                        orders.apply(eye -> eye.overLimit() && eye.overSpecCharged())),
                new DashboardResponses.SmartThin(orders.apply(RxEye::smartThin), orders.apply(RxEye::smartThinOver)),
                new DashboardResponses.Prism(orders.apply(DashboardServiceImpl::hasPrism),
                        ordersBy(current, DashboardServiceImpl::prismRange), prismBases(current)),
                new DashboardResponses.Tint(orders.apply(DashboardServiceImpl::hasTint), ordersBy(current, RxEye::tintType),
                        ordersBy(current, DashboardServiceImpl::tintDensityLabel)),
                specialCoatings);
    }

    private static Map<String, Long> eyesByPower(List<RxEye> eyes) {
        Map<String, Long> ranges = new LinkedHashMap<>();
        for (String range : POWER_RANGES) ranges.put(range, 0L);
        for (RxEye eye : eyes) ranges.merge(powerRange(eye.sph()), 1L, Long::sum);
        return ranges;
    }

    private static String powerRange(BigDecimal sph) {
        if (sph.compareTo(BigDecimal.valueOf(3)) > 0) return "HYPEROPIA_HIGH";
        if (sph.signum() > 0) return "HYPEROPIA";
        if (sph.compareTo(BigDecimal.valueOf(-2)) >= 0) return "MYOPIA_LIGHT";
        if (sph.compareTo(BigDecimal.valueOf(-6)) >= 0) return "MYOPIA_MODERATE";
        if (sph.compareTo(BigDecimal.valueOf(-10)) >= 0) return "MYOPIA_HIGH";
        return "MYOPIA_VERY_HIGH";
    }

    private static boolean beyondCyl(RxEye eye, int limit) {
        return eye.cyl().abs().compareTo(BigDecimal.valueOf(limit)) > 0;
    }

    private static long eyesBeyondCyl(List<RxEye> eyes, int limit) {
        return eyes.stream().filter(eye -> beyondCyl(eye, limit)).count();
    }

    private static long orderCount(List<RxEye> eyes, Predicate<RxEye> condition) {
        return eyes.stream().filter(condition).map(RxEye::orderId).distinct().count();
    }

    /** Orders per value: both eyes of an order with the same value count once; eyes without a value are left out. */
    private static List<NamedCount> ordersBy(List<RxEye> eyes, Function<RxEye, String> value) {
        Map<String, Set<Long>> orders = new LinkedHashMap<>();
        for (RxEye eye : eyes) {
            String key = value.apply(eye);
            if (key != null) orders.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(eye.orderId());
        }
        return orders.entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey(), entry.getKey(), entry.getValue().size())).toList();
    }

    private static boolean hasPrism(RxEye eye) {
        return isPositive(eye.prism());
    }

    private static boolean hasTint(RxEye eye) {
        return eye.tintType() != null;
    }

    private static String tintDensityLabel(RxEye eye) {
        return eye.tintDensity() == null ? null : eye.tintDensity().toString();
    }

    private static String prismRange(RxEye eye) {
        if (!hasPrism(eye)) return null;
        if (eye.prism().compareTo(BigDecimal.ONE) <= 0) return "0-1";
        return eye.prism().compareTo(BigDecimal.valueOf(3)) <= 0 ? "1-3" : ">3";
    }

    /** An order with two base directions counts in both. */
    private static List<NamedCount> prismBases(List<RxEye> eyes) {
        return List.of(
                new NamedCount("BI", "BI", orderCount(eyes, eye -> isPositive(eye.prismBaseIn()))),
                new NamedCount("BO", "BO", orderCount(eyes, eye -> isPositive(eye.prismBaseOut()))),
                new NamedCount("BU", "BU", orderCount(eyes, eye -> isPositive(eye.prismBaseUp()))),
                new NamedCount("BD", "BD", orderCount(eyes, eye -> isPositive(eye.prismBaseDown()))));
    }

    private static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    // ---- Source rows behind a figure

    @Override
    public PageResponse<DashboardResponses.SourceRow> sources(DashboardSourceFilter f, Pageable pageable) {
        checkSourcePermission(f.getScreen());
        validateSourceMetric(f.getScreen(), f.getMetric(), f.getKey(), false);
        boolean showAmount = SecurityUtils.hasRole("DIRECTOR");
        var query = new DashboardSourceRepository.DashboardSourceQuery(f.getFrom(), f.getTo(), f.getLensGroup(), f.getScreen(),
                f.getMetric(), f.getKey(), f.getAttribute(), f.getHeatX(), f.getHeatY());
        var rows = sourceRepository.dashboardSources(query, pageable.getPageSize(), pageable.getOffset()).stream()
                .map(row -> sourceRow(row, showAmount)).toList();
        long total = sourceRepository.dashboardSourceCount(query);
        int pages = total == 0 ? 0 : (int) Math.ceil((double) total / pageable.getPageSize());
        return new PageResponse<>(rows, pageable.getPageNumber(), pageable.getPageSize(), total, pages,
                pageable.getPageNumber() + 1 >= pages);
    }

    private static DashboardResponses.SourceRow sourceRow(SourceLens row, boolean showAmount) {
        return new DashboardResponses.SourceRow(row.id(), row.sourceDate(), row.orderCode(), row.jobNo(), row.dealerCode(),
                row.product(), row.side(), row.sph(), row.cyl(), row.axis(), row.addPower(), formatPrism(row), services(row),
                row.blankCode(), row.index(), row.base(), row.dia(), row.brand(), row.defectGroup(), row.detectionStage(),
                row.disposition(), showAmount ? row.totalAmount() : null);
    }

    private static List<String> services(SourceLens row) {
        List<String> values = new ArrayList<>();
        if (row.services() != null && !row.services().isBlank()) values.addAll(List.of(row.services().split("\u001F")));
        if (row.tintType() != null) {
            values.add("Tint " + row.tintType() + (row.tintDensity() == null ? "" : " " + row.tintDensity() + "%"));
        }
        if (row.mirrorColor() != null) values.add("Mirror " + row.mirrorColor());
        return values;
    }

    private static String formatPrism(SourceLens row) {
        List<String> parts = new ArrayList<>();
        addPrism(parts, "B.I", row.prismBaseIn());
        addPrism(parts, "B.O", row.prismBaseOut());
        addPrism(parts, "B.U", row.prismBaseUp());
        addPrism(parts, "B.D", row.prismBaseDown());
        if (!parts.isEmpty()) return String.join(" · ", parts);
        return row.prism() == null || row.prism().signum() == 0 ? null : row.prism().toPlainString();
    }

    private static void addPrism(List<String> parts, String label, BigDecimal value) {
        if (isPositive(value)) parts.add(label + " " + value.toPlainString());
    }

    // ---- Excel (UC-DR-05)

    @Override
    @Transactional
    public byte[] export(String screen, DashboardExportFilter f) {
        checkSourcePermission(screen);
        String metric = f.getMetric();
        validateSourceMetric(screen, metric, f.getKey(), true);
        boolean commercial = Set.of("revenue", "design").contains(metric);
        if (commercial && hideCommercialData()) throw new AppException(ErrorCode.FORBIDDEN);

        var current = exportValues(screen, metric, f.getFrom(), f.getTo(), f);
        // The alert table shows only the groups above the threshold, so the details are limited to them.
        var query = new DashboardSourceRepository.DashboardSourceQuery(f.getFrom(), f.getTo(), f.getLensGroup(), screen, metric,
                f.getKey(), f.getAttribute(), f.getHeatX(), f.getHeatY(), "alert".equals(metric) ? current.keySet() : null);
        long sourceCount = sourceRepository.dashboardSourceCount(query);
        if (sourceCount > MAX_EXPORT_ROWS) throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        var previous = exportValues(screen, metric, f.getCompareFrom(), f.getCompareTo(), f);
        Set<String> labels = new LinkedHashSet<>(current.keySet());
        labels.addAll(previous.keySet());
        if (f.getKey() != null && !f.getKey().isBlank()) labels.retainAll(Set.of(f.getKey()));

        // UC-DR-05 Exc 2.1. A rate of 0 % is data; a count of 0 is not.
        boolean rate = Set.of("defectMonth", "cell").contains(metric);
        if (sourceCount == 0 && labels.stream().noneMatch(label -> rate
                || current.getOrDefault(label, BigDecimal.ZERO).signum() != 0
                || previous.getOrDefault(label, BigDecimal.ZERO).signum() != 0)) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }

        List<List<Object>> data = labels.stream().map(label -> comparedRow(label,
                current.getOrDefault(label, BigDecimal.ZERO), previous.getOrDefault(label, BigDecimal.ZERO))).toList();
        List<List<Object>> details = sourceRepository.dashboardSources(query, MAX_EXPORT_ROWS, 0).stream()
                .map(row -> detailRow(sourceRow(row, commercial))).toList();
        authEventRepository.save(AuthEvent.builder().userId(currentUserId()).eventType(AuthEventType.EXPORT)
                .detail("Dashboard export: " + screen + "/" + metric + "; sourceRows=" + sourceCount).build());
        return excelExporter.export(List.of(
                new WorkbookSheet("Metadata", List.of("Field", "Value"), metadata(screen, f)),
                new WorkbookSheet("Data", List.of("Item", "Current", "Comparison", "Difference", "Change percent"), data),
                new WorkbookSheet("Details", List.of("Date", "Order code", "JOB number", "Dealer code", "Product", "Eye", "SPH",
                        "CYL", "Axis", "ADD", "Prism", "Blank code", "Index", "Base", "Diameter", "Brand", "Defect group",
                        "Detection stage", "Disposition", "Amount"), details)));
    }

    private static List<List<Object>> metadata(String screen, DashboardExportFilter f) {
        return List.of(
                List.of("Screen", screen),
                List.of("Selection", f.getMetric()),
                List.of("Exported by", SecurityUtils.getCurrentUsername().orElse(String.valueOf(currentUserId()))),
                List.of("Exported at", DateTimeUtils.now()),
                List.of("Period from", f.getFrom()),
                List.of("Period to", f.getTo()),
                List.of("Comparison from", f.getCompareFrom()),
                List.of("Comparison to", f.getCompareTo()),
                List.of("Lens group", f.getLensGroup() == null ? "ALL" : f.getLensGroup()),
                List.of("Selected key", f.getKey() == null ? "" : f.getKey()),
                List.of("Attribute", f.getAttribute()),
                List.of("Heat X", f.getHeatX()),
                List.of("Heat Y", f.getHeatY()));
    }

    private static List<Object> detailRow(DashboardResponses.SourceRow row) {
        return Arrays.asList(row.date(), row.orderCode(), row.jobNo(), row.dealerCode(), row.product(), row.eye(), row.sph(),
                row.cyl(), row.axis(), row.add(), row.prism(), row.blankCode(), row.index(), row.base(), row.dia(), row.brand(),
                row.defectGroup(), row.detectionStage(), row.disposition(), row.amount());
    }

    private static List<Object> comparedRow(String label, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current.subtract(previous);
        BigDecimal percent = previous.signum() == 0 ? null
                : difference.multiply(BigDecimal.valueOf(100)).divide(previous.abs(), 2, RoundingMode.HALF_UP);
        return Arrays.asList(label, current, previous, difference, percent);
    }

    /** The exported series: item label -> value of the period. */
    private Map<String, BigDecimal> exportValues(String screen, String metric, LocalDate from, LocalDate to,
            DashboardExportFilter f) {
        String group = f.getLensGroup();
        if ("blanks".equals(screen)) return blankExportValues(metric, blankRepository.blankRows(from, to, group));
        if ("rx-technical".equals(screen)) return rxExportValues(metric, rxRepository.rxRows(from, to, group), f.getKey());
        return switch (metric) {
            case "lenses" -> single(metric, overviewRepository.produced(from, to, group));
            case "revenue" -> Map.of(metric, overviewRepository.revenue(from, to, group));
            case "pairs" -> single(metric, overviewRepository.deliveredPairs(from, to, group));
            case "warranty" -> single(metric, overviewRepository.warrantyCases(from, to, group));
            case "warrantyResult" -> counts(named(overviewRepository.warrantyByResult(from, to, group)));
            case "defects" -> single(metric, overviewRepository.defectiveLenses(from, to, group));
            case "defectGroup" -> counts(named(overviewRepository.defectGroups(from, to, group)));
            case "defectMonth" -> rates(overviewRepository.monthlyDefects(from, to, group), MonthDefects::month,
                    MonthDefects::defects, MonthDefects::lenses);
            case "design" -> sums(overviewRepository.revenueByDesign(from, to, group), ReportRows.DesignRevenue::design,
                    ReportRows.DesignRevenue::revenue);
            case "month" -> series(overviewRepository.outputByGroup(from, to, group), row -> row.month() + "|" + row.lensGroup(),
                    ReportRows.MonthOutput::count);
            case "alert" -> {
                var thresholds = thresholds();
                yield series(overviewRepository.designIndexDefects(from, to, group).stream()
                        .filter(row -> reachesAlert(row, thresholds)).toList(),
                        row -> row.design() + "|" + row.index(), DesignIndexDefects::defects);
            }
            case "row" -> sums(productRepository.productRows(from, to, normalizedAttribute(f.getAttribute()), group),
                    ProductFigures::value, ProductFigures::sold);
            case "cell" -> rates(productRepository.heatRows(from, to, normalizedAttribute(f.getHeatX()),
                    normalizedAttribute(f.getHeatY()), group), row -> row.x() + "|" + row.y(),
                    HeatFigures::defects, HeatFigures::lenses);
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private static Map<String, BigDecimal> blankExportValues(String metric, List<BlankUsage> rows) {
        return switch (metric) {
            case "blanks" -> single(metric, total(rows, BlankUsage::used));
            case "remake" -> single(metric, total(rows, BlankUsage::remake));
            case "indexBase" -> series(rows, row -> row.index() + "|" + (row.base() == null ? "N/A" : row.base()),
                    BlankUsage::used);
            case "dia" -> series(rows, DashboardServiceImpl::diaLabel, BlankUsage::used);
            case "add" -> series(rows, DashboardServiceImpl::addLabel, BlankUsage::used);
            case "brand" -> series(rows, BlankUsage::brand, BlankUsage::used);
            case "family" -> series(rows, BlankUsage::family, BlankUsage::remake);
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private static Map<String, BigDecimal> rxExportValues(String metric, List<RxEye> eyes, String key) {
        boolean hasKey = key != null && !key.isBlank();
        return switch (metric) {
            case "orders" -> single(metric, orderCount(eyes, eye -> true));
            case "eyes" -> single(metric, eyes.size());
            case "overSpec" -> single(metric, orderCount(eyes, RxEye::overLimit));
            case "smartThin" -> single(metric, orderCount(eyes, RxEye::smartThin));
            case "smartThinOver" -> single(metric, orderCount(eyes, RxEye::smartThinOver));
            case "MIRROR" -> single(metric, orderCount(eyes, RxEye::mirrorCoating));
            case "BLUE_RELAX_PHOTOCHROMIC" -> single(metric, orderCount(eyes, RxEye::blueRelaxPhotochromic));
            case "index" -> series(eyes, RxEye::index, eye -> 1L);
            case "power" -> series(eyes, eye -> eye.index() + "|" + powerRange(eye.sph()), eye -> 1L);
            case "cyl" -> highCylSeries(eyes);
            case "prismPower" -> countsByKey(ordersBy(eyes, DashboardServiceImpl::prismRange));
            case "prismBase" -> countsByKey(prismBases(eyes));
            case "tintType" -> countsByKey(ordersBy(eyes, RxEye::tintType));
            case "tintDensity" -> countsByKey(ordersBy(eyes, DashboardServiceImpl::tintDensityLabel));
            case "prism", "tint" -> {
                if (hasKey) throw new AppException(ErrorCode.BAD_REQUEST);
                yield single(metric, "prism".equals(metric) ? orderCount(eyes, DashboardServiceImpl::hasPrism)
                        : orderCount(eyes, DashboardServiceImpl::hasTint));
            }
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private static Map<String, BigDecimal> highCylSeries(List<RxEye> eyes) {
        Map<String, BigDecimal> series = new LinkedHashMap<>();
        for (RxEye eye : eyes) {
            for (int limit : HIGH_CYL_LIMITS) {
                if (beyondCyl(eye, limit)) series.merge(eye.index() + "|" + limit, BigDecimal.ONE, BigDecimal::add);
            }
        }
        return series;
    }

    private static Map<String, BigDecimal> single(String metric, long value) {
        return Map.of(metric, BigDecimal.valueOf(value));
    }

    private static Map<String, BigDecimal> counts(List<NamedCount> rows) {
        return series(rows, NamedCount::key, NamedCount::count);
    }

    /** Prism and tint counts; the file lists them in hash order of the key, which exports have always had. */
    private static Map<String, BigDecimal> countsByKey(List<NamedCount> rows) {
        return rows.stream().collect(Collectors.toMap(NamedCount::key, row -> BigDecimal.valueOf(row.count())));
    }

    /** Sum of a count per label, in the order of the rows. */
    private static <T> Map<String, BigDecimal> series(List<T> rows, Function<T, String> label, Function<T, Long> count) {
        return sums(rows, label, row -> BigDecimal.valueOf(count.apply(row)));
    }

    private static <T> Map<String, BigDecimal> sums(List<T> rows, Function<T, String> label, Function<T, BigDecimal> measure) {
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        for (T row : rows) sums.merge(label.apply(row), measure.apply(row), BigDecimal::add);
        return sums;
    }

    /** Defect rate (%) per label; labels below the minimum sample are left out, as on the screen (GBR-DR-04). */
    private <T> Map<String, BigDecimal> rates(List<T> rows, Function<T, String> label, Function<T, Long> defects,
            Function<T, Long> lenses) {
        BigDecimal minSample = BigDecimal.valueOf(thresholds().minSample());
        var counts = series(rows, label, defects);
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        series(rows, label, lenses).forEach((item, sample) -> {
            if (sample.signum() > 0 && sample.compareTo(minSample) >= 0) {
                rates.put(item, counts.get(item).multiply(BigDecimal.valueOf(100)).divide(sample, 2, RoundingMode.HALF_UP));
            }
        });
        return rates;
    }

    // ---- Shared by the screens

    private DashboardResponses.Meta meta(DashboardFilter f) {
        boolean comparisonHasData = overviewRepository.produced(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup()) > 0
                || overviewRepository.revenue(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup()).signum() > 0;
        return new DashboardResponses.Meta(new DashboardResponses.Period(f.getFrom(), f.getTo()),
                new DashboardResponses.Period(f.getCompareFrom(), f.getCompareTo()), comparisonHasData, thresholds());
    }

    private DashboardResponses.Thresholds thresholds() {
        return new DashboardResponses.Thresholds(param("DEFECT_RATE_TARGET_PERCENT", 5), param("DASHBOARD_ALERT_PERCENT", 10),
                param("DASHBOARD_ALERT_MIN_LENSES", 15).intValue(), param("DASHBOARD_MIN_SAMPLE", 10).intValue());
    }

    /** A system parameter, or its seeded default when it is missing or not a number. */
    private BigDecimal param(String key, int fallback) {
        return parameterRepository.findByParamKey(key).map(parameter -> {
            try {
                return new BigDecimal(parameter.getParamValue());
            } catch (NumberFormatException | NullPointerException e) {
                return BigDecimal.valueOf(fallback);
            }
        }).orElse(BigDecimal.valueOf(fallback));
    }

    private static Compared comparedCount(DashboardFilter f, BiFunction<LocalDate, LocalDate, Long> figure) {
        return compared(f, (from, to) -> BigDecimal.valueOf(figure.apply(from, to)));
    }

    private static Compared compared(DashboardFilter f, BiFunction<LocalDate, LocalDate, BigDecimal> figure) {
        return new Compared(figure.apply(f.getFrom(), f.getTo()), figure.apply(f.getCompareFrom(), f.getCompareTo()));
    }

    private static Compared compared(long current, long previous) {
        return new Compared(BigDecimal.valueOf(current), BigDecimal.valueOf(previous));
    }

    private static List<NamedCount> named(List<ReportRows.NamedCount> rows) {
        return rows.stream().map(row -> new NamedCount(row.key(), row.name(), row.count())).toList();
    }

    private static String normalizedAttribute(String attribute) {
        String value = attribute == null ? "LENS_TYPE" : attribute.toUpperCase(Locale.ROOT);
        return ATTRIBUTES.contains(value) ? value : "LENS_TYPE";
    }

    private static void checkSourcePermission(String screen) {
        String required = switch (screen.toLowerCase(Locale.ROOT)) {
            case "blanks" -> "DASHBOARD_BLANK_VIEW";
            case "rx-technical" -> "DASHBOARD_RX_VIEW";
            case "overview", "products" -> "DASHBOARD_OVERVIEW_VIEW";
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
        if (!SecurityUtils.hasAuthority(required)) throw new AppException(ErrorCode.FORBIDDEN);
    }

    private static void validateSourceMetric(String screen, String metric, String key, boolean export) {
        Set<String> allowed = switch (screen.toLowerCase(Locale.ROOT)) {
            case "overview" -> Set.of("lenses", "revenue", "pairs", "warranty", "warrantyResult", "defects", "month",
                    "defectMonth", "defectGroup", "design", "alert");
            case "products" -> Set.of("row", "cell");
            case "blanks" -> Set.of("blanks", "remake", "indexBase", "dia", "add", "brand", "family");
            case "rx-technical" -> Set.of("orders", "eyes", "index", "power", "cyl", "overSpec", "smartThin", "smartThinOver",
                    "prism", "prismPower", "prismBase", "tint", "tintType", "tintDensity", "MIRROR", "BLUE_RELAX_PHOTOCHROMIC");
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
        if (!allowed.contains(metric)) throw new AppException(ErrorCode.BAD_REQUEST);
        // Tiles have no key; every other figure is a chart item.
        Set<String> keyOptional = Set.of("lenses", "revenue", "warranty", "defects", "blanks", "remake", "overSpec",
                "smartThin", "smartThinOver", "prism", "tint", "MIRROR", "BLUE_RELAX_PHOTOCHROMIC");
        if (!export && !keyOptional.contains(metric) && (key == null || key.isBlank())) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
    }

    /** GBR-LL-24: the Lab Leader sees the quality figures without revenue and prices. */
    private static boolean hideCommercialData() {
        return SecurityUtils.hasRole("LAB_LEADER") && !SecurityUtils.hasRole("DIRECTOR");
    }

    private static Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
