package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.report.DashboardService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {
    private final AnalyticsRepository analytics;
    private final SystemParameterRepository parameterRepository;
    private final ExcelExporter excelExporter;
    private final AuthEventRepository authEventRepository;

    @Override
    public DashboardResponses.Overview overview(DashboardFilter f) {
        var meta = meta(f);
        boolean hideCommercial = hideCommercialData();
        var tiles = new DashboardResponses.Tiles(
                compared((from,to) -> analytics.produced(from,to,f.getLensGroup()), f),
                hideCommercial ? new DashboardResponses.Compared(null, null)
                        : comparedDecimal((from,to) -> analytics.revenue(from,to,f.getLensGroup()), f),
                compared((from,to) -> analytics.deliveredPairs(from,to,f.getLensGroup()), f),
                compared((from,to) -> analytics.warrantyCases(from,to,f.getLensGroup()), f),
                compared((from,to) -> analytics.defectiveLenses(from,to,f.getLensGroup()), f));
        var warranty = named(analytics.warrantyByResult(f.getFrom(), f.getTo(), f.getLensGroup()));
        var trend = analytics.monthlyDefects(f.getFrom(), f.getTo(), f.getLensGroup()).stream()
                .map(r -> new DashboardResponses.MonthDefect(text(r,"month"), number(r,"lenses"), number(r,"defects"))).toList();
        Map<String,Map<String,Object>> byMonth = new LinkedHashMap<>();
        for (var row : analytics.outputByGroup(f.getFrom(), f.getTo(), f.getLensGroup())) {
            String month = text(row,"month");
            Map<String,Object> target = byMonth.computeIfAbsent(month, key -> {
                Map<String,Object> value = new LinkedHashMap<>(); value.put("month", key);
                value.put("FF_PRO",0L); value.put("SV",0L); value.put("BF",0L); return value;
            });
            target.put(text(row,"lens_group"), number(row,"count"));
        }
        var groups = named(analytics.defectGroups(f.getFrom(), f.getTo(), f.getLensGroup()));
        var revenue = hideCommercial ? List.<DashboardResponses.DesignRevenue>of()
                : analytics.revenueByDesign(f.getFrom(), f.getTo(), f.getLensGroup()).stream()
                .map(r -> new DashboardResponses.DesignRevenue(text(r,"design"), decimal(r,"revenue"))).toList();
        BigDecimal alertPercent = meta.thresholds().alertPercent(); int min = meta.thresholds().alertMinLenses();
        var alerts = analytics.designIndexDefects(f.getFrom(), f.getTo(), f.getLensGroup()).stream()
                .filter(r -> number(r,"lenses") >= min && number(r,"lenses") > 0
                        && BigDecimal.valueOf(number(r,"defects") * 100.0 / number(r,"lenses"))
                        .compareTo(alertPercent) >= 0)
                .map(r -> new DashboardResponses.Alert(text(r,"design"), text(r,"index"),
                        number(r,"lenses"), number(r,"defects"))).toList();
        return new DashboardResponses.Overview(meta, tiles, warranty, trend,
                new ArrayList<>(byMonth.values()), groups, revenue, alerts);
    }

    @Override
    public DashboardResponses.Products products(DashboardFilter f) {
        boolean hideCommercial = hideCommercialData();
        String attribute = normalizedAttribute(f.getAttribute());
        Map<String,Map<String,Object>> previous = analytics.productRows(
                f.getCompareFrom(), f.getCompareTo(), attribute, f.getLensGroup())
                .stream().collect(Collectors.toMap(r -> text(r,"value"), Function.identity(), (a,b)->a));
        var rows = analytics.productRows(f.getFrom(), f.getTo(), attribute, f.getLensGroup()).stream().map(row -> {
            Map<String,Object> old = previous.get(text(row,"value"));
            return new DashboardResponses.ProductRow(text(row,"value"),
                    new DashboardResponses.Compared(decimal(row,"sold"), old == null ? BigDecimal.ZERO : decimal(old,"sold")),
                    hideCommercial ? null : decimal(row,"revenue"), number(row,"pairs"), number(row,"lenses"),
                    number(row,"defects"), number(row,"warranty_cases"));
        }).toList();
        String x = normalizedAttribute(f.getHeatX()); String y = normalizedAttribute(f.getHeatY());
        List<DashboardResponses.HeatCell> cells = analytics.heatRows(
                f.getFrom(), f.getTo(), x, y, f.getLensGroup()).stream()
                .map(r -> new DashboardResponses.HeatCell(text(r,"x"), text(r,"y"),
                        number(r,"lenses"),number(r,"defects"))).toList();
        List<String> xs = cells.stream().map(DashboardResponses.HeatCell::x).distinct().toList();
        List<String> ys = cells.stream().map(DashboardResponses.HeatCell::y).distinct().toList();
        return new DashboardResponses.Products(meta(f), attribute, rows,
                new DashboardResponses.Heat(x,y,xs,ys,cells));
    }

    @Override
    public DashboardResponses.Blanks blanks(DashboardFilter f) {
        var current = analytics.blankRows(f.getFrom(), f.getTo(), f.getLensGroup());
        var previous = analytics.blankRows(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup());
        long used = current.stream().mapToLong(r -> number(r,"used")).sum();
        long remake = current.stream().mapToLong(r -> number(r,"remake")).sum();
        long usedOld = previous.stream().mapToLong(r -> number(r,"used")).sum();
        long remakeOld = previous.stream().mapToLong(r -> number(r,"remake")).sum();
        Map<String, DashboardResponses.IndexBase> indexBaseMap = new LinkedHashMap<>();
        Map<String, DashboardResponses.BlankLoss> familyLossMap = new LinkedHashMap<>();
        for (var r : current) {
            String idx = text(r, "index");
            String base = text(r, "base");
            long rowUsed = number(r, "used");
            long rowRemake = number(r, "remake");
            if (idx != null && base != null) {
                indexBaseMap.merge(idx + "|" + base,
                        new DashboardResponses.IndexBase(idx, base, rowUsed),
                        (a, b) -> new DashboardResponses.IndexBase(idx, base, a.count() + b.count()));
            }
            String family = text(r, "family");
            if (family != null) {
                familyLossMap.merge(family,
                        new DashboardResponses.BlankLoss(family, rowUsed, rowRemake),
                        (a, b) -> new DashboardResponses.BlankLoss(family, a.used() + b.used(), a.remake() + b.remake()));
            }
        }
        return new DashboardResponses.Blanks(meta(f), analytics.firstBlankDate(),
                new DashboardResponses.BlankTiles(compared(used,usedOld), compared(remake,remakeOld)),
                new ArrayList<>(indexBaseMap.values()), aggregateNamed(current,"dia"), aggregateNamed(current,"add_power"),
                aggregateNamed(current,"brand"), new ArrayList<>(familyLossMap.values()));
    }

    @Override
    public DashboardResponses.RxTechnical rxTechnical(DashboardFilter f) {
        var current = analytics.rxRows(f.getFrom(), f.getTo(), f.getLensGroup());
        var previous = analytics.rxRows(f.getCompareFrom(), f.getCompareTo(), f.getLensGroup());
        var currentOrders = distinct(current,"order_id"); var previousOrders = distinct(previous,"order_id");
        Map<String,List<Map<String,Object>>> byIndex = current.stream().collect(Collectors.groupingBy(r -> text(r,"index")));
        List<DashboardResponses.PowerByIndex> power = byIndex.entrySet().stream().map(entry -> {
            Map<String,Long> ranges = new LinkedHashMap<>();
            for (String key : List.of("MYOPIA_LIGHT","MYOPIA_MODERATE","MYOPIA_HIGH","MYOPIA_VERY_HIGH","HYPEROPIA","HYPEROPIA_HIGH")) ranges.put(key,0L);
            for (var row : entry.getValue()) ranges.compute(powerRange(decimal(row,"sph")), (k,v)->v+1);
            return new DashboardResponses.PowerByIndex(entry.getKey(),entry.getValue().size(),ranges);
        }).toList();
        List<DashboardResponses.HighCyl> cyl = byIndex.entrySet().stream().map(e -> new DashboardResponses.HighCyl(
                e.getKey(),e.getValue().size(),countCyl(e.getValue(),2),countCyl(e.getValue(),3),countCyl(e.getValue(),4))).toList();
        Set<Long> over = ids(current,r -> bool(r,"over_limit")); Set<Long> overOld = ids(previous,r -> bool(r,"over_limit"));
        Set<Long> prism = ids(current,r -> decimal(r,"prism").signum()!=0); Set<Long> prismOld = ids(previous,r -> decimal(r,"prism").signum()!=0);
        List<DashboardResponses.NamedCount> bases = List.of(
                baseCount(current,"BI","prism_base_in"),baseCount(current,"BO","prism_base_out"),
                baseCount(current,"BU","prism_base_up"),baseCount(current,"BD","prism_base_down"));
        Set<Long> tint = ids(current,r -> r.get("tint_type") != null); Set<Long> tintOld = ids(previous,r -> r.get("tint_type") != null);
        var tintType = ordersBy(current, r -> text(r,"tint_type"));
        var tintDensity = ordersBy(current, r -> text(r,"tint_density"));
        var smartThin = compared(ids(current,r -> bool(r,"smart_thin")).size(),
                ids(previous,r -> bool(r,"smart_thin")).size());
        var smartThinOver = compared(ids(current,r -> bool(r,"smart_thin_over")).size(),
                ids(previous,r -> bool(r,"smart_thin_over")).size());
        Set<Long> charged = ids(current,r -> bool(r,"over_limit") && bool(r,"over_spec_charged"));
        Set<Long> chargedOld = ids(previous,r -> bool(r,"over_limit") && bool(r,"over_spec_charged"));
        // PENDING GBR-DR-07: the catalog has no service for polarised lenses yet, so that group is not returned.
        var specialCoatings = List.of(
                coating("MIRROR","Mirror coating","mirror_coating",current,previous),
                coating("BLUE_RELAX_PHOTOCHROMIC","Blue Relax on photochromic","blue_relax_photochromic",current,previous));
        return new DashboardResponses.RxTechnical(meta(f), compared(currentOrders.size(),previousOrders.size()),
                compared(current.size(),previous.size()), power,cyl,
                new DashboardResponses.ComparedPair(compared(over.size(),overOld.size()),
                        compared(charged.size(),chargedOld.size())),
                new DashboardResponses.SmartThin(smartThin, smartThinOver),
                new DashboardResponses.Prism(compared(prism.size(),prismOld.size()),aggregatePrism(current),bases),
                new DashboardResponses.Tint(compared(tint.size(),tintOld.size()),tintType,tintDensity),
                specialCoatings);
    }

    @Override
    public PageResponse<DashboardResponses.SourceRow> sources(DashboardSourceFilter f, Pageable pageable) {
        checkSourcePermission(f.getScreen());
        validateSourceMetric(f.getScreen(), f.getMetric(), f.getKey(), false);
        boolean showAmount = SecurityUtils.hasRole("DIRECTOR");
        var sourceQuery = new AnalyticsRepository.DashboardSourceQuery(f.getFrom(), f.getTo(),
                f.getLensGroup(), f.getScreen(), f.getMetric(), f.getKey(), f.getAttribute(),
                f.getHeatX(), f.getHeatY());
        var rows = analytics.dashboardSources(sourceQuery,
                pageable.getPageSize(),pageable.getOffset()).stream()
                .map(r -> new DashboardResponses.SourceRow(longObject(r,"id"),date(r,"source_date"),text(r,"order_code"),
                        text(r,"job_no"),text(r,"dealer_code"),text(r,"product"),text(r,"side"),decimalNullable(r,"sph"),
                        decimalNullable(r,"cyl"),integer(r,"axis"),decimalNullable(r,"add_power"),formatPrism(r),services(r),
                        text(r,"blank_code"),text(r,"index"),decimalNullable(r,"base"),integer(r,"dia"),text(r,"brand"),
                        text(r,"defect_group"),text(r,"detection_stage"),text(r,"disposition"),
                        showAmount ? decimalNullable(r,"total_amount") : null)).toList();
        long total = analytics.dashboardSourceCount(sourceQuery);
        int pages = total == 0 ? 0 : (int)Math.ceil((double)total/pageable.getPageSize());
        return new PageResponse<>(rows,pageable.getPageNumber(),pageable.getPageSize(),total,pages,pageable.getPageNumber()+1>=pages);
    }

    @Override
    @Transactional
    public byte[] export(String screen, DashboardExportFilter filter) {
        checkSourcePermission(screen);
        String metric = filter.getMetric();
        validateSourceMetric(screen, metric, filter.getKey(), true);
        boolean commercial = Set.of("revenue", "design").contains(metric);
        if (commercial && hideCommercialData()) throw new AppException(ErrorCode.FORBIDDEN);

        var currentAlerts = "alert".equals(metric)
                ? exportValues(screen, metric, filter.getFrom(), filter.getTo(), filter) : null;
        var query = new AnalyticsRepository.DashboardSourceQuery(filter.getFrom(), filter.getTo(),
                filter.getLensGroup(), screen, metric, filter.getKey(), filter.getAttribute(),
                filter.getHeatX(), filter.getHeatY(), currentAlerts == null ? null : currentAlerts.keySet());
        long sourceCount = analytics.dashboardSourceCount(query);
        if (sourceCount > 50_000) throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        var current = currentAlerts == null
                ? exportValues(screen, metric, filter.getFrom(), filter.getTo(), filter) : currentAlerts;
        var previous = exportValues(screen, metric, filter.getCompareFrom(), filter.getCompareTo(), filter);
        Set<String> labels = new LinkedHashSet<>(current.keySet());
        labels.addAll(previous.keySet());
        if (filter.getKey() != null && !filter.getKey().isBlank()) labels.retainAll(Set.of(filter.getKey()));
        List<List<Object>> data = labels.stream()
                .map(label -> comparedRow(label, current.getOrDefault(label, BigDecimal.ZERO),
                        previous.getOrDefault(label, BigDecimal.ZERO))).toList();

        // UC-DR-05 Exc 2.1. A rate of 0 % is data; a count of 0 is not.
        boolean rate = Set.of("defectMonth", "cell").contains(metric);
        if (sourceCount == 0 && labels.stream().noneMatch(label -> rate
                || current.getOrDefault(label, BigDecimal.ZERO).signum() != 0
                || previous.getOrDefault(label, BigDecimal.ZERO).signum() != 0)) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }

        boolean showAmount = commercial && !hideCommercialData();
        List<List<Object>> details = analytics.dashboardSources(query, 50_000, 0).stream()
                .map(row -> java.util.Arrays.<Object>asList(date(row, "source_date"), text(row, "order_code"),
                        text(row, "job_no"), text(row, "dealer_code"), text(row, "product"), text(row, "side"),
                        decimalNullable(row, "sph"), decimalNullable(row, "cyl"), integer(row, "axis"),
                        decimalNullable(row, "add_power"), formatPrism(row), text(row, "blank_code"),
                        text(row, "index"), decimalNullable(row, "base"), integer(row, "dia"), text(row, "brand"),
                        text(row, "defect_group"), text(row, "detection_stage"), text(row, "disposition"),
                        showAmount ? decimalNullable(row, "total_amount") : null)).toList();
        authEventRepository.save(AuthEvent.builder().userId(currentUserId()).eventType(AuthEventType.EXPORT)
                .detail("Dashboard export: " + screen + "/" + metric + "; sourceRows=" + sourceCount).build());
        List<List<Object>> metadata = List.of(
                List.of("Screen", screen), List.of("Selection", metric),
                List.of("Exported by", SecurityUtils.getCurrentUsername().orElse(String.valueOf(currentUserId()))),
                List.of("Exported at", vn.ipoms.util.DateTimeUtils.now()), List.of("Period from", filter.getFrom()),
                List.of("Period to", filter.getTo()), List.of("Comparison from", filter.getCompareFrom()),
                List.of("Comparison to", filter.getCompareTo()),
                List.of("Lens group", filter.getLensGroup() == null ? "ALL" : filter.getLensGroup()),
                List.of("Selected key", filter.getKey() == null ? "" : filter.getKey()),
                List.of("Attribute", filter.getAttribute()), List.of("Heat X", filter.getHeatX()),
                List.of("Heat Y", filter.getHeatY()));
        return excelExporter.export(List.of(
                new ExcelExporter.WorkbookSheet("Metadata", List.of("Field", "Value"), metadata),
                new ExcelExporter.WorkbookSheet("Data", List.of("Item", "Current", "Comparison",
                        "Difference", "Change percent"), data),
                new ExcelExporter.WorkbookSheet("Details", List.of("Date", "Order code", "JOB number",
                        "Dealer code", "Product", "Eye", "SPH", "CYL", "Axis", "ADD", "Prism",
                        "Blank code", "Index", "Base", "Diameter", "Brand", "Defect group",
                        "Detection stage", "Disposition", "Amount"), details)));
    }

    private Map<String, BigDecimal> exportValues(String screen, String metric, LocalDate from,
            LocalDate to, DashboardExportFilter f) {
        String group = f.getLensGroup();
        if ("blanks".equals(screen)) return blankExportValues(metric, analytics.blankRows(from, to, group));
        if ("rx-technical".equals(screen)) return rxExportValues(metric, analytics.rxRows(from, to, group), f.getKey());
        return switch (metric) {
            case "lenses" -> Map.of(metric, BigDecimal.valueOf(analytics.produced(from, to, group)));
            case "revenue" -> Map.of(metric, analytics.revenue(from, to, group));
            case "pairs" -> Map.of(metric, BigDecimal.valueOf(analytics.deliveredPairs(from, to, group)));
            case "warranty" -> Map.of(metric, BigDecimal.valueOf(analytics.warrantyCases(from, to, group)));
            case "warrantyResult" -> exportSeries(analytics.warrantyByResult(from, to, group), "key", "count");
            case "defects" -> Map.of(metric, BigDecimal.valueOf(analytics.defectiveLenses(from, to, group)));
            case "defectGroup" -> exportSeries(analytics.defectGroups(from, to, group), "key", "count");
            case "defectMonth" -> exportRates(analytics.monthlyDefects(from, to, group),
                    "month", "defects", "lenses", param("DASHBOARD_MIN_SAMPLE", 10).intValue());
            case "design" -> exportSeries(analytics.revenueByDesign(from, to, group), "design", "revenue");
            case "month" -> exportSeries(analytics.outputByGroup(from, to, group), "month|lens_group", "count");
            case "alert" -> exportSeries(analytics.designIndexDefects(from, to, group).stream()
                    .filter(row -> number(row, "lenses") >= param("DASHBOARD_ALERT_MIN_LENSES",15).intValue()
                            && number(row, "lenses") > 0
                            && decimal(row, "defects").multiply(BigDecimal.valueOf(100)).compareTo(
                                    decimal(row, "lenses").multiply(param("DASHBOARD_ALERT_PERCENT",10))) >= 0)
                    .toList(), "design|index", "defects");
            case "row" -> exportSeries(analytics.productRows(from, to, normalizedAttribute(f.getAttribute()), group),
                    "value", "sold");
            case "cell" -> exportRates(analytics.heatRows(from, to, normalizedAttribute(f.getHeatX()),
                    normalizedAttribute(f.getHeatY()), group), "x|y", "defects", "lenses",
                    param("DASHBOARD_MIN_SAMPLE", 10).intValue());
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private Map<String, BigDecimal> blankExportValues(String metric, List<Map<String, Object>> rows) {
        return switch (metric) {
            case "blanks", "remake" -> Map.of(metric, rows.stream()
                    .map(row -> decimal(row, metric.equals("remake") ? "remake" : "used"))
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            case "indexBase" -> exportSeries(rows, "index|base", "used");
            case "dia" -> exportSeries(rows, "dia", "used");
            case "add" -> exportSeries(rows, "add_power", "used");
            case "brand" -> exportSeries(rows, "brand", "used");
            case "family" -> exportSeries(rows, "family", "remake");
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private Map<String, BigDecimal> rxExportValues(String metric, List<Map<String, Object>> rows, String key) {
        return switch (metric) {
            case "orders" -> Map.of(metric, BigDecimal.valueOf(distinct(rows, "order_id").size()));
            case "eyes" -> Map.of(metric, BigDecimal.valueOf(rows.size()));
            case "overSpec", "smartThin", "smartThinOver" -> {
                String column = switch (metric) {
                    case "overSpec" -> "over_limit";
                    case "smartThin" -> "smart_thin";
                    default -> "smart_thin_over";
                };
                yield Map.of(metric, BigDecimal.valueOf(ids(rows, row -> bool(row, column)).size()));
            }
            case "MIRROR", "BLUE_RELAX_PHOTOCHROMIC" -> Map.of(metric, BigDecimal.valueOf(ids(rows,
                    row -> bool(row, "MIRROR".equals(metric) ? "mirror_coating" : "blue_relax_photochromic")).size()));
            case "index", "power", "cyl" -> {
                Map<String, BigDecimal> series = new LinkedHashMap<>();
                for (var row : rows) {
                    String index = text(row, "index");
                    if ("index".equals(metric)) series.merge(index, BigDecimal.ONE, BigDecimal::add);
                    if ("power".equals(metric)) series.merge(index + "|" + powerRange(decimal(row, "sph")),
                            BigDecimal.ONE, BigDecimal::add);
                    if ("cyl".equals(metric)) {
                        for (int limit : List.of(2, 3, 4)) {
                            if (decimal(row, "cyl").abs().compareTo(BigDecimal.valueOf(limit)) > 0) {
                                series.merge(index + "|" + limit, BigDecimal.ONE, BigDecimal::add);
                            }
                        }
                    }
                }
                yield series;
            }
            case "prism", "prismPower", "prismBase", "tint", "tintType", "tintDensity" -> {
                if ("prismPower".equals(metric)) yield comparedCounts(aggregatePrism(rows));
                if ("prismBase".equals(metric)) yield comparedCounts(List.of(baseCount(rows, "BI","prism_base_in"),
                        baseCount(rows, "BO","prism_base_out"), baseCount(rows, "BU","prism_base_up"),
                        baseCount(rows, "BD","prism_base_down")));
                if ("tintType".equals(metric)) yield comparedCounts(ordersBy(rows, r -> text(r,"tint_type")));
                if ("tintDensity".equals(metric)) yield comparedCounts(ordersBy(rows, r -> text(r,"tint_density")));
                if (key != null && !key.isBlank()) throw new AppException(ErrorCode.BAD_REQUEST);
                yield Map.of(metric, BigDecimal.valueOf(ids(rows, row -> metric.equals("prism")
                        ? decimal(row, "prism").signum() != 0 : row.get("tint_type") != null).size()));
            }
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
    }

    private Map<String, BigDecimal> comparedCounts(List<DashboardResponses.NamedCount> counts) {
        return counts.stream().collect(Collectors.toMap(DashboardResponses.NamedCount::key,
                value -> BigDecimal.valueOf(value.count())));
    }

    private Map<String, BigDecimal> exportSeries(List<Map<String, Object>> rows, String keys, String measure) {
        Map<String, BigDecimal> series = new LinkedHashMap<>();
        for (var row : rows) {
            String label = java.util.Arrays.stream(keys.split("\\|"))
                    .map(key -> row.get(key) == null ? ("add_power".equals(key) ? "SV" : "N/A") : text(row, key))
                    .collect(Collectors.joining("|"));
            series.merge(label, decimal(row, measure), BigDecimal::add);
        }
        return series;
    }

    private Map<String, BigDecimal> exportRates(List<Map<String, Object>> rows, String keys,
            String numerator, String denominator, int minSample) {
        var counts = exportSeries(rows, keys, numerator);
        var samples = exportSeries(rows, keys, denominator);
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        samples.forEach((label, sample) -> {
            if (sample.signum() > 0 && sample.compareTo(BigDecimal.valueOf(minSample)) >= 0) {
                rates.put(label, counts.get(label).multiply(BigDecimal.valueOf(100))
                        .divide(sample, 2, RoundingMode.HALF_UP));
            }
        });
        return rates;
    }

    private List<Object> comparedRow(String label, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current.subtract(previous);
        BigDecimal percent = previous.signum() == 0 ? null : difference.multiply(BigDecimal.valueOf(100))
                .divide(previous.abs(),2,RoundingMode.HALF_UP);
        return java.util.Arrays.<Object>asList(label,current,previous,difference,percent);
    }

    private DashboardResponses.Meta meta(DashboardFilter f) {
        var thresholds = new DashboardResponses.Thresholds(param("DEFECT_RATE_TARGET_PERCENT",5),
                param("DASHBOARD_ALERT_PERCENT",10),param("DASHBOARD_ALERT_MIN_LENSES",15).intValue(),
                param("DASHBOARD_MIN_SAMPLE",10).intValue());
        boolean has = analytics.produced(f.getCompareFrom(),f.getCompareTo(),f.getLensGroup()) > 0
                || analytics.revenue(f.getCompareFrom(),f.getCompareTo(),f.getLensGroup()).signum()>0;
        return new DashboardResponses.Meta(new DashboardResponses.Period(f.getFrom(),f.getTo()),
                new DashboardResponses.Period(f.getCompareFrom(),f.getCompareTo()),has,thresholds);
    }

    private DashboardResponses.Compared compared(BiDateLong fn, DashboardFilter f) { return compared(fn.apply(f.getFrom(),f.getTo()),fn.apply(f.getCompareFrom(),f.getCompareTo())); }
    private DashboardResponses.Compared comparedDecimal(BiDateDecimal fn, DashboardFilter f) { return new DashboardResponses.Compared(fn.apply(f.getFrom(),f.getTo()),fn.apply(f.getCompareFrom(),f.getCompareTo())); }
    private DashboardResponses.Compared compared(long a,long b) { return new DashboardResponses.Compared(BigDecimal.valueOf(a),BigDecimal.valueOf(b)); }
    private List<DashboardResponses.NamedCount> named(List<Map<String,Object>> rows) { return rows.stream().map(r -> new DashboardResponses.NamedCount(text(r,"key"),text(r,"name"),number(r,"count"))).toList(); }
    /** Blanks used per value; a blank without ADD is an SV blank, named as in the export and the source list. */
    private List<DashboardResponses.NamedCount> aggregateNamed(List<Map<String,Object>> rows,String field) {
        return exportSeries(rows, field, "used").entrySet().stream()
                .map(e -> new DashboardResponses.NamedCount(e.getKey(), e.getKey(), e.getValue().longValue())).toList();
    }
    /** Orders per value of an RX row: both eyes of an order with the same value count once (UC-DR-04). */
    private List<DashboardResponses.NamedCount> ordersBy(List<Map<String,Object>> rows, Function<Map<String,Object>,String> value) {
        Map<String,Set<Long>> orders = new LinkedHashMap<>();
        for (var row : rows) {
            String key = value.apply(row);
            if (key != null) orders.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(longObject(row,"order_id"));
        }
        return orders.entrySet().stream()
                .map(e -> new DashboardResponses.NamedCount(e.getKey(), e.getKey(), e.getValue().size())).toList();
    }
    private Set<Long> distinct(List<Map<String,Object>> rows,String key){return rows.stream().map(r->longObject(r,key)).filter(java.util.Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));}
    private Set<Long> ids(List<Map<String,Object>> rows,java.util.function.Predicate<Map<String,Object>> p){return rows.stream().filter(p).map(r->longObject(r,"order_id")).collect(Collectors.toSet());}
    private long countCyl(List<Map<String,Object>> rows,int limit){return rows.stream().filter(r->decimal(r,"cyl").abs().compareTo(BigDecimal.valueOf(limit))>0).count();}
    private DashboardResponses.SpecialCoating coating(String key,String name,String column,List<Map<String,Object>> current,List<Map<String,Object>> previous) {
        return new DashboardResponses.SpecialCoating(key,name,compared(ids(current,r -> bool(r,column)).size(),ids(previous,r -> bool(r,column)).size()));
    }
    private DashboardResponses.NamedCount baseCount(List<Map<String,Object>> rows,String key,String field){return new DashboardResponses.NamedCount(key,key,ids(rows,r->decimal(r,field).signum()>0).size());}
    private List<DashboardResponses.NamedCount> aggregatePrism(List<Map<String,Object>> rows) {
        return ordersBy(rows, row -> {
            BigDecimal prism = decimal(row,"prism").abs();
            if (prism.signum() == 0) return null;
            return prism.compareTo(BigDecimal.ONE) <= 0 ? "0-1" : prism.compareTo(BigDecimal.valueOf(3)) <= 0 ? "1-3" : ">3";
        });
    }
    private String powerRange(BigDecimal sph){if(sph.compareTo(BigDecimal.valueOf(3))>0)return "HYPEROPIA_HIGH";if(sph.signum()>0)return "HYPEROPIA";if(sph.compareTo(BigDecimal.valueOf(-2))>=0)return "MYOPIA_LIGHT";if(sph.compareTo(BigDecimal.valueOf(-6))>=0)return "MYOPIA_MODERATE";if(sph.compareTo(BigDecimal.valueOf(-10))>=0)return "MYOPIA_HIGH";return "MYOPIA_VERY_HIGH";}
    private String normalizedAttribute(String s){String v=s==null?"LENS_TYPE":s.toUpperCase(Locale.ROOT);return Set.of("LENS_TYPE","DESIGN","INDEX","MATERIAL","COLOR","FEATURE","COATING").contains(v)?v:"LENS_TYPE";}
    private void checkSourcePermission(String screen) {
        String required = switch (screen.toLowerCase(Locale.ROOT)) {
            case "blanks" -> "DASHBOARD_BLANK_VIEW";
            case "rx-technical" -> "DASHBOARD_RX_VIEW";
            case "overview", "products" -> "DASHBOARD_OVERVIEW_VIEW";
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
        if (!SecurityUtils.hasAuthority(required)) throw new AppException(ErrorCode.FORBIDDEN);
    }
    private void validateSourceMetric(String screen, String metric, String key, boolean export) {
        Set<String> allowed = switch (screen.toLowerCase(Locale.ROOT)) {
            case "overview" -> Set.of("lenses", "revenue", "pairs", "warranty", "warrantyResult", "defects",
                    "month", "defectMonth", "defectGroup", "design", "alert");
            case "products" -> Set.of("row", "cell");
            case "blanks" -> Set.of("blanks", "remake", "indexBase", "dia", "add", "brand", "family");
            case "rx-technical" -> Set.of("orders", "eyes", "index", "power", "cyl", "overSpec", "smartThin",
                    "smartThinOver", "prism", "prismPower", "prismBase", "tint", "tintType", "tintDensity", "MIRROR", "BLUE_RELAX_PHOTOCHROMIC");
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
        if (!allowed.contains(metric)) throw new AppException(ErrorCode.BAD_REQUEST);
        Set<String> keyOptional = Set.of("lenses", "revenue", "warranty", "defects", "blanks",
                "remake", "overSpec", "smartThin", "smartThinOver", "prism", "tint", "MIRROR", "BLUE_RELAX_PHOTOCHROMIC");
        // PENDING values for prism/tint are optional because their top-level tiles have no key.
        if (!export && !keyOptional.contains(metric) && (key == null || key.isBlank())) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
    }
    private boolean hideCommercialData() {
        return SecurityUtils.hasRole("LAB_LEADER") && !SecurityUtils.hasRole("DIRECTOR");
    }
    private List<String> services(Map<String,Object> row) {
        List<String> values = new ArrayList<>();
        String raw = text(row,"services");
        if (raw != null && !raw.isBlank()) values.addAll(List.of(raw.split("\u001F")));
        String tint = text(row,"tint_type");
        if (tint != null) values.add("Tint " + tint
                + (row.get("tint_density") == null ? "" : " " + text(row,"tint_density") + "%"));
        if (text(row,"mirror_color") != null) values.add("Mirror " + text(row,"mirror_color"));
        return values;
    }
    private String formatPrism(Map<String,Object> row) {
        List<String> parts = new ArrayList<>();
        addPrism(parts,"B.I",decimalNullable(row,"prism_base_in"));
        addPrism(parts,"B.O",decimalNullable(row,"prism_base_out"));
        addPrism(parts,"B.U",decimalNullable(row,"prism_base_up"));
        addPrism(parts,"B.D",decimalNullable(row,"prism_base_down"));
        if (!parts.isEmpty()) return String.join(" · ",parts);
        BigDecimal total=decimalNullable(row,"prism");
        return total==null||total.signum()==0?null:total.toPlainString();
    }
    private void addPrism(List<String> parts,String label,BigDecimal value) {
        if (value!=null&&value.signum()>0) parts.add(label+" "+value.toPlainString());
    }
    private BigDecimal param(String key,int fallback){return parameterRepository.findByParamKey(key).map(p->{try{return new BigDecimal(p.getParamValue());}catch(Exception e){return BigDecimal.valueOf(fallback);}}).orElse(BigDecimal.valueOf(fallback));}
    private String text(Map<String,Object> r,String k){Object v=r.get(k);return v==null?null:String.valueOf(v);} private long number(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof Number n?n.longValue():0;} private BigDecimal decimal(Map<String,Object> r,String k){BigDecimal v=decimalNullable(r,k);return v==null?BigDecimal.ZERO:v;} private BigDecimal decimalNullable(Map<String,Object> r,String k){Object v=r.get(k);return v==null?null:v instanceof BigDecimal b?b:new BigDecimal(v.toString());} private Long longObject(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof Number n?n.longValue():null;} private Integer integer(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof Number n?n.intValue():null;} private boolean bool(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof Boolean b?b:v instanceof Number n&&n.intValue()!=0;} private LocalDate date(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof java.sql.Date d?d.toLocalDate():v instanceof LocalDate d?d:null;}
    private Long currentUserId(){return SecurityUtils.getCurrentUserId().orElseThrow(()->new AppException(ErrorCode.UNAUTHORIZED));}
    @FunctionalInterface private interface BiDateLong { long apply(LocalDate a,LocalDate b); }
    @FunctionalInterface private interface BiDateDecimal { BigDecimal apply(LocalDate a,LocalDate b); }
}
