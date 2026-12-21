package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.ProductionSourceFilter;
import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.EmployeeRow;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.Figures;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.QcFigures;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.QcInspectorRow;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.SourceRow;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.StageRef;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.StageRow;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.infrastructure.excel.ExcelExporter.WorkbookSheet;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductionReportRepository;
import vn.ipoms.repository.report.ReportRows.AttributedDefects;
import vn.ipoms.repository.report.ReportRows.FirstPass;
import vn.ipoms.repository.report.ReportRows.QcCount;
import vn.ipoms.repository.report.ReportRows.StageRun;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.report.ProductionStatisticsService;
import vn.ipoms.service.report.WorkerOutputRules;
import vn.ipoms.service.report.WorkerOutputRules.OutputGroup;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductionStatisticsServiceImpl implements ProductionStatisticsService {

    private final ProductionReportRepository production;
    private final OverviewReportRepository overview;
    private final ExcelExporter exporter;
    private final AuthEventRepository authEventRepository;

    // ---- Statistics (UC-AC-13)

    @Override
    public ProductionStatisticsResponse getStatistics(ProductionStatisticsFilter f) {
        var current = new Records(
                production.productionRows(f.getFrom(), f.getTo(), f.getStageId(), f.getEmployeeId()),
                production.attributedDefectRows(f.getFrom(), f.getTo(), f.getStageId(), f.getEmployeeId()));
        var previous = new Records(
                production.productionRows(f.getCompareFrom(), f.getCompareTo(), f.getStageId(), f.getEmployeeId()),
                production.attributedDefectRows(f.getCompareFrom(), f.getCompareTo(), f.getStageId(), f.getEmployeeId()));
        var currentTotal = totals(current, overview.produced(f.getFrom(), f.getTo(), null),
                production.qcFirstPass(f.getFrom(), f.getTo()));
        var previousTotal = totals(previous, overview.produced(f.getCompareFrom(), f.getCompareTo(), null),
                production.qcFirstPass(f.getCompareFrom(), f.getCompareTo()));
        return ProductionStatisticsResponse.builder()
                .period(new ProductionStatisticsResponse.Period(f.getFrom(), f.getTo()))
                .comparison(new ProductionStatisticsResponse.Period(f.getCompareFrom(), f.getCompareTo()))
                .comparisonHasData(!previous.runs().isEmpty() || previousTotal.produced() > 0)
                .totals(new ProductionStatisticsResponse.Totals(currentTotal, previousTotal))
                .employees(employees(current, previous))
                .qcInspectors(qcInspectors(production.qcRows(f.getFrom(), f.getTo()),
                        production.qcRows(f.getCompareFrom(), f.getCompareTo())))
                .build();
    }

    /** The stage records and attributed defects of one period, or of one employee or stage in it. */
    private record Records(List<StageRun> runs, List<AttributedDefects> defects) {

        static final Records NONE = new Records(List.of(), List.of());

        /** Split by a key; a key with only runs or only defects is kept, so the parts add up to the whole. */
        Map<Long, Records> by(Function<StageRun, Long> runKey, Function<AttributedDefects, Long> defectKey) {
            Map<Long, List<StageRun>> runsByKey = groupBy(runs, runKey);
            Map<Long, List<AttributedDefects>> defectsByKey = groupBy(defects, defectKey);
            Map<Long, Records> parts = new LinkedHashMap<>();
            for (Long key : union(runsByKey, defectsByKey)) {
                parts.put(key, new Records(runsByKey.getOrDefault(key, List.of()), defectsByKey.getOrDefault(key, List.of())));
            }
            return parts;
        }
    }

    private static List<EmployeeRow> employees(Records current, Records previous) {
        var currentParts = current.by(StageRun::workerId, AttributedDefects::workerId);
        var previousParts = previous.by(StageRun::workerId, AttributedDefects::workerId);
        return employeeIds(currentParts, previousParts).stream().map(id -> employee(id,
                currentParts.getOrDefault(id, Records.NONE), previousParts.getOrDefault(id, Records.NONE))).toList();
    }

    /** Employees with stage records first (current, then comparison), then those who only have attributed defects. */
    private static Set<Long> employeeIds(Map<Long, Records> current, Map<Long, Records> previous) {
        Set<Long> ids = new LinkedHashSet<>();
        for (var parts : List.of(current, previous)) {
            parts.forEach((id, records) -> {
                if (!records.runs().isEmpty()) ids.add(id);
            });
        }
        ids.addAll(current.keySet());
        ids.addAll(previous.keySet());
        return ids;
    }

    private static EmployeeRow employee(Long id, Records current, Records previous) {
        var currentStages = current.by(StageRun::stageId, AttributedDefects::stageId);
        var previousStages = previous.by(StageRun::stageId, AttributedDefects::stageId);
        List<StageRow> stages = union(currentStages, previousStages).stream()
                .map(stageId -> stageRow(currentStages.getOrDefault(stageId, Records.NONE),
                        previousStages.getOrDefault(stageId, Records.NONE)))
                .sorted(Comparator.comparing(row -> row.stage().seqNo())).toList();
        StageRun run = firstRun(current, previous);
        AttributedDefects defects = run != null ? null : firstDefects(current, previous);
        return new EmployeeRow(id, run != null ? run.employeeCode() : defects.employeeCode(),
                run != null ? run.fullName() : defects.fullName(), figures(current, 0), figures(previous, 0), stages);
    }

    private static StageRow stageRow(Records current, Records previous) {
        StageRun run = firstRun(current, previous);
        AttributedDefects defects = run != null ? null : firstDefects(current, previous);
        StageRef stage = run != null ? stage(run.stageId(), run.stageNo(), run.stageName())
                : stage(defects.stageId(), defects.stageNo(), defects.stageName());
        boolean batch = run != null ? run.batchStage() : defects.batchStage();
        return new StageRow(stage, batch ? "BATCH" : "LENS", figures(current, 0), figures(previous, 0));
    }

    private static StageRun firstRun(Records current, Records previous) {
        return !current.runs().isEmpty() ? current.runs().get(0) : previous.runs().isEmpty() ? null : previous.runs().get(0);
    }

    private static AttributedDefects firstDefects(Records current, Records previous) {
        return !current.defects().isEmpty() ? current.defects().get(0) : previous.defects().get(0);
    }

    /** Shared figures from WorkerOutputRules, plus the Accountant figures: batches, actual / standard minutes. */
    private static Figures figures(Records records, long produced) {
        var shared = WorkerOutputRules.Shared.of(records.runs(), records.defects());
        long actual = 0;
        long standard = 0;
        Set<String> batchCodes = new LinkedHashSet<>();
        for (StageRun run : records.runs()) {
            if (!WorkerOutputRules.finished(run)) continue;
            if (run.batchStage() && run.batchCode() != null) batchCodes.add(run.batchCode());
            actual += WorkerOutputRules.minutes(run);
            // The standard time is per lens, or per run at a batch stage.
            standard += (long) run.standardMinutes() * (run.batchStage() ? 1 : Math.max(1, run.quantity()));
        }
        return new Figures(shared.output(), batchCodes.size(), shared.original(), shared.rework(), shared.remake(), 0, 0,
                actual, standard, shared.fastFinishes(), shared.ngQty(), shared.attributedDefects(),
                shared.original() + shared.rework(), produced);
    }

    /** First-pass yield and produced lenses exist only for the whole selection (GBR-AC-12). */
    private static Figures totals(Records records, long produced, FirstPass firstPass) {
        Figures f = figures(records, produced);
        return new Figures(f.lenses(), f.batches(), f.original(), f.rework(), f.remakes(), firstPass.inspected(),
                firstPass.passedFirst(), f.actualMinutes(), f.standardMinutes(), f.fastScans(), f.ngQty(),
                f.attributedDefects(), f.finishedLenses(), f.produced());
    }

    private static List<QcInspectorRow> qcInspectors(List<QcCount> current, List<QcCount> previous) {
        var currentById = groupBy(current, QcCount::employeeId);
        var previousById = groupBy(previous, QcCount::employeeId);
        return union(currentById, previousById).stream().map(id -> {
            QcCount sample = currentById.containsKey(id) ? currentById.get(id).get(0) : previousById.get(id).get(0);
            return new QcInspectorRow(id, sample.employeeCode(), sample.fullName(),
                    qcFigures(currentById.getOrDefault(id, List.of())), qcFigures(previousById.getOrDefault(id, List.of())));
        }).toList();
    }

    private static QcFigures qcFigures(List<QcCount> rows) {
        long qc1 = 0;
        long qc2 = 0;
        long passed = 0;
        long failed = 0;
        for (QcCount row : rows) {
            if ("QC1".equals(row.checkpoint())) qc1 += row.count();
            else qc2 += row.count();
            if ("PASS".equals(row.result())) passed += row.count();
            else failed += row.count();
        }
        return new QcFigures(qc1, qc2, passed, failed);
    }

    private static <T> Map<Long, List<T>> groupBy(List<T> rows, Function<T, Long> key) {
        return rows.stream().collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.toList()));
    }

    private static Set<Long> union(Map<Long, ?> first, Map<Long, ?> second) {
        Set<Long> keys = new LinkedHashSet<>(first.keySet());
        keys.addAll(second.keySet());
        return keys;
    }

    // ---- Source records behind a figure (UC-AC-13 step 6.1)

    @Override
    public PageResponse<SourceRow> getSources(ProductionSourceFilter f, Pageable pageable) {
        // "Produced" counts lenses that passed QC2 whatever the stage and employee filter, so its records are inspections.
        List<StageRun> runs = "produced".equalsIgnoreCase(f.getMetric()) ? production.producedLensRows(f.getFrom(), f.getTo())
                : production.productionRows(f.getFrom(), f.getTo(), f.getStageId(), f.getEmployeeId()).stream()
                        .filter(run -> sourceMatches(run, f.getMetric())).toList();
        int from = Math.min((int) pageable.getOffset(), runs.size());
        int to = Math.min(from + pageable.getPageSize(), runs.size());
        List<SourceRow> content = runs.subList(from, to).stream().map(ProductionStatisticsServiceImpl::source).toList();
        int pages = runs.isEmpty() ? 0 : (int) Math.ceil((double) runs.size() / pageable.getPageSize());
        return new PageResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), runs.size(), pages,
                to >= runs.size());
    }

    /** Records behind a figure, by the same rules as the figure itself (WorkerOutputRules). */
    private static boolean sourceMatches(StageRun run, String metric) {
        boolean finished = WorkerOutputRules.finished(run);
        return switch (metric.toLowerCase(Locale.ROOT)) {
            case "original" -> finished && WorkerOutputRules.group(run) == OutputGroup.ORIGINAL;
            case "rework" -> finished && WorkerOutputRules.group(run) == OutputGroup.REWORK;
            case "remakes" -> finished && WorkerOutputRules.group(run) == OutputGroup.REMAKE;
            case "fast" -> WorkerOutputRules.fast(run);
            case "ng" -> run.ngQty() > 0;
            default -> finished;
        };
    }

    private static SourceRow source(StageRun run) {
        OutputGroup group = WorkerOutputRules.group(run);
        return new SourceRow(run.id(), run.jobNo(), run.orderCode(), stage(run.stageId(), run.stageNo(), run.stageName()),
                run.fullName(), run.startedAt(), run.completedAt(), run.quantity(), run.batchCode(), run.qcResult(), run.status(),
                run.ngQty(), group == OutputGroup.REMAKE, WorkerOutputRules.fast(run), WorkerOutputRules.minutes(run),
                run.standardMinutes(), group.name());
    }

    private static StageRef stage(Long id, Integer stageNo, String name) {
        return new StageRef(id, "STAGE_" + stageNo, name, stageNo);
    }

    // ---- Excel (UC-AC-12)

    /** Upper bound of stage records in one export (GBR-AC-12). */
    private static final int MAX_EXPORT_SOURCE_ROWS = 50_000;
    private static final String ALL = "All";
    /**
     * Figures of the Summary sheet in the column order of the AC-13 table; each gets period, comparison, difference, % change.
     * Shared figures carry the names of Worker Statistics (ĐX-24): Output (lenses), NG, Attributed defects, Abnormally fast.
     */
    private static final List<String> SUMMARY_FIGURES = List.of("Output (lenses)", "Original", "Rework", "Remake",
            "Coating batches", "NG", "Attributed defects", "Defect rate (%)", "First-pass QC yield (%)",
            "Time vs standard (%)", "Abnormally fast");

    /**
     * UC-AC-12: the statistics being viewed as .xlsx. Figures and the comparison follow the AC-13 screen: counts show the
     * difference and the % change ("New" when the comparison is 0), rates (defect rate, first-pass yield, time against
     * standard, in %) show the difference in points only. First-pass yield is attributed only at the total (TOTAL row).
     */
    @Override
    @Transactional
    public byte[] export(ProductionStatisticsFilter f) {
        ProductionStatisticsResponse stats = getStatistics(f);
        List<StageRun> runs = production.productionRows(f.getFrom(), f.getTo(), f.getStageId(), f.getEmployeeId());
        if (runs.isEmpty() && stats.employees().isEmpty()) throw new AppException(ErrorCode.EXPORT_NO_DATA);
        if (runs.size() > MAX_EXPORT_SOURCE_ROWS) throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);

        List<List<Object>> details = runs.stream().map(run -> detailRow(source(run))).toList();
        byte[] file;
        try {
            file = exporter.export(List.of(
                    new WorkbookSheet("Metadata", List.of("Field", "Value"), metadata(f, stats, details.size())),
                    new WorkbookSheet("Summary", summaryHeaders(), summary(stats)),
                    new WorkbookSheet("Details", List.of("JOB number", "Order code", "Stage code", "Stage", "Employee",
                            "Finish time", "Lenses", "Output group", "QC result", "Status", "NG", "Actual minutes",
                            "Standard minutes", "Abnormally fast"), details)));
        } catch (RuntimeException e) {
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED);
        }
        // Written once the file exists, so a failed export leaves no event.
        authEventRepository.save(AuthEvent.builder().userId(SecurityUtils.getCurrentUserId().orElse(null))
                .eventType(AuthEventType.EXPORT).detail(eventDetail(f, details.size())).build());
        return file;
    }

    private static String eventDetail(ProductionStatisticsFilter f, int rows) {
        return "Export PRODUCTION_STATISTICS; periodType=" + Objects.requireNonNullElse(f.getPeriodType(), "-")
                + "; period=" + f.getFrom() + ".." + f.getTo()
                + "; comparisonType=" + Objects.requireNonNullElse(f.getComparisonType(), "-")
                + "; comparison=" + f.getCompareFrom() + ".." + f.getCompareTo()
                + "; stageId=" + Objects.requireNonNullElse(f.getStageId(), ALL)
                + "; employeeId=" + Objects.requireNonNullElse(f.getEmployeeId(), ALL)
                + "; rows=" + rows;
    }

    private static List<List<Object>> metadata(ProductionStatisticsFilter f, ProductionStatisticsResponse stats, int rows) {
        String stage = f.getStageId() == null ? ALL : stats.employees().stream()
                .flatMap(employee -> employee.stages().stream()).map(StageRow::stage)
                .filter(ref -> f.getStageId().equals(ref.id())).findFirst()
                .map(ref -> ref.stageName() + " (id " + ref.id() + ")").orElse("id " + f.getStageId());
        String employee = f.getEmployeeId() == null ? ALL : stats.employees().stream()
                .filter(row -> f.getEmployeeId().equals(row.employeeId())).findFirst()
                .map(row -> row.name() + " (" + row.employeeCode() + ")").orElse("id " + f.getEmployeeId());
        return List.of(
                List.of("Exported by", SecurityUtils.getCurrentUsername()
                        .orElse(String.valueOf(SecurityUtils.getCurrentUserId().orElse(null)))),
                List.of("Exported at", LocalDateTime.now()),
                List.of("Period type", Objects.requireNonNullElse(f.getPeriodType(), "-")),
                List.of("Period from", f.getFrom()),
                List.of("Period to", f.getTo()),
                List.of("Comparison type", Objects.requireNonNullElse(f.getComparisonType(), "-")),
                List.of("Comparison from", f.getCompareFrom()),
                List.of("Comparison to", f.getCompareTo()),
                List.of("Stage", stage),
                List.of("Employee", employee),
                List.of("Source rows", rows));
    }

    private static List<String> summaryHeaders() {
        List<String> headers = new ArrayList<>(List.of("Employee code", "Employee", "Stage code", "Stage", "Unit"));
        for (String figure : SUMMARY_FIGURES) {
            boolean rate = figure.endsWith("(%)");
            headers.addAll(List.of(figure + " - period", figure + " - comparison",
                    figure + (rate ? " - difference (points)" : " - difference"), figure + " - % change"));
        }
        return headers;
    }

    private static List<List<Object>> summary(ProductionStatisticsResponse stats) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(summaryRow("TOTAL", "All employees", null, null, "LENS", stats.totals().current(), stats.totals().previous()));
        for (var employee : stats.employees()) {
            for (var stage : employee.stages()) {
                rows.add(summaryRow(employee.employeeCode(), employee.name(), stage.stage().stageCode(),
                        stage.stage().stageName(), stage.unit(), stage.current(), stage.previous()));
            }
        }
        return rows;
    }

    private static List<Object> detailRow(SourceRow row) {
        return Arrays.asList(row.jobNo(), row.orderCode(), row.stage().stageCode(), row.stage().stageName(),
                row.employeeName(), row.finishedAt(), row.quantity(), row.outputGroup(), row.qcResult(), row.status(),
                row.ngQty(), row.actualMinutes(), row.standardMinutes(), row.fast());
    }

    /** One Summary row: 4 cells per figure of SUMMARY_FIGURES; output is always in lenses, batches have their own figure. */
    private static List<Object> summaryRow(String code, String name, String stageCode, String stageName, String unit,
            Figures current, Figures previous) {
        List<Object> row = new ArrayList<>(Arrays.asList(code, name, stageCode, stageName, unit));
        addCount(row, current.lenses(), previous.lenses());
        addCount(row, current.original(), previous.original());
        addCount(row, current.rework(), previous.rework());
        addCount(row, current.remakes(), previous.remakes());
        addCount(row, current.batches(), previous.batches());
        addCount(row, current.ngQty(), previous.ngQty());
        addCount(row, current.attributedDefects(), previous.attributedDefects());
        // Defect rate (GBR-AC-12, as on AC-13): NG / (lenses of FINISHED non-Remake executions + NG).
        addRate(row, rate(current.ngQty(), current.finishedLenses() + current.ngQty()),
                rate(previous.ngQty(), previous.finishedLenses() + previous.ngQty()));
        addRate(row, rate(current.qcPassedFirst(), current.qcInspected()), rate(previous.qcPassedFirst(), previous.qcInspected()));
        addRate(row, rate(current.actualMinutes(), current.standardMinutes()),
                rate(previous.actualMinutes(), previous.standardMinutes()));
        addCount(row, current.fastScans(), previous.fastScans());
        return row;
    }

    /** Count: difference and % change; "New" when the comparison is 0 and the period is not (AC-13, GBR-AC-12). */
    private static void addCount(List<Object> row, long current, long previous) {
        Object change;
        if (current == 0 && previous == 0) change = null;
        else if (previous == 0) change = "New";
        else change = BigDecimal.valueOf(current - previous).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(Math.abs(previous)), 1, RoundingMode.HALF_UP);
        row.addAll(Arrays.asList(current, previous, current - previous, change));
    }

    /** Rate in %: difference in points, no % change (as on the AC-13 screen); empty when there is nothing to compute from. */
    private static void addRate(List<Object> row, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current == null || previous == null ? null : current.subtract(previous);
        row.addAll(Arrays.asList(current, previous, difference, null));
    }

    /** numerator / denominator × 100 to 1 decimal (defect rate, first-pass yield, time against standard), null without a denominator. */
    private static BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) return null;
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }
}
