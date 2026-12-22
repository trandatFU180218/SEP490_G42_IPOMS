package vn.ipoms.service.report.impl;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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

    /** Upper bound of stage records in one export (GBR-AC-12). */
    private static final int MAX_EXPORT_SOURCE_ROWS = 50_000;

    private final ProductionReportRepository production;
    private final OverviewReportRepository overview;
    private final ExcelExporter exporter;
    private final AuthEventRepository authEventRepository;

    // ---- Statistics (UC-AC-13)

    @Override
    public ProductionStatisticsResponse getStatistics(ProductionStatisticsFilter filter) {
        return statistics(filter,
                production.productionRows(filter.getFrom(), filter.getTo(), filter.getStageId(),
                filter.getEmployeeId()));
    }

    /**
     * {@code runs} = the stage records of the period; an export needs them too, so they are read once by the caller.
     */
    private ProductionStatisticsResponse statistics(ProductionStatisticsFilter filter, List<StageRun> runs) {
        var current = new Records(runs,
                production.attributedDefectRows(filter.getFrom(), filter.getTo(), filter.getStageId(),
                filter.getEmployeeId()));
        var previous = new Records(
                production.productionRows(filter.getCompareFrom(), filter.getCompareTo(), filter.getStageId(),
                filter.getEmployeeId()), production.attributedDefectRows(filter.getCompareFrom(),
                filter.getCompareTo(), filter.getStageId(), filter.getEmployeeId()));
        var currentTotal = totals(current, overview.produced(filter.getFrom(), filter.getTo(), null),
                production.qcFirstPass(filter.getFrom(), filter.getTo()));
        var previousTotal = totals(previous, overview.produced(filter.getCompareFrom(), filter.getCompareTo(), null),
                production.qcFirstPass(filter.getCompareFrom(), filter.getCompareTo()));

        return ProductionStatisticsResponse.builder()
                .period(new ProductionStatisticsResponse.Period(filter.getFrom(), filter.getTo()))
                .comparison(new ProductionStatisticsResponse.Period(filter.getCompareFrom(), filter.getCompareTo()))
                .comparisonHasData(!previous.runs().isEmpty() || previousTotal.produced() > 0)
                .totals(new ProductionStatisticsResponse.Totals(currentTotal, previousTotal))
                .employees(employees(current, previous))
                .qcInspectors(qcInspectors(production.qcRows(filter.getFrom(), filter.getTo()),
                        production.qcRows(filter.getCompareFrom(), filter.getCompareTo())))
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
                parts.put(key, new Records(runsByKey.getOrDefault(key, List.of()),
                        defectsByKey.getOrDefault(key, List.of())));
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
                if (!records.runs().isEmpty()) {
                    ids.add(id);
                }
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
        return !current.runs().isEmpty() ? current.runs().get(0) : previous.runs().isEmpty() ? null : previous.runs()
                .get(0);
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
            if (!WorkerOutputRules.finished(run)) {
                continue;
            }

            if (run.batchStage() && run.batchCode() != null) {
                batchCodes.add(run.batchCode());
            }

            actual += WorkerOutputRules.minutes(run);
            // The standard time is per lens, or per run at a batch stage.
            standard += (long) run.standardMinutes() * (run.batchStage() ? 1 : Math.max(1, run.quantity()));
        }

        return new Figures(shared.output(), batchCodes.size(), shared.original(), shared.rework(), shared.remake(), 0,
                0, actual, standard, shared.fastFinishes(), shared.ngQty(), shared.attributedDefects(),
                shared.original() + shared.rework(), produced);
    }

    /** First-pass yield and produced lenses exist only for the whole selection (GBR-AC-12). */
    private static Figures totals(Records records, long produced, FirstPass firstPass) {
        Figures base = figures(records, produced);
        return new Figures(base.lenses(), base.batches(), base.original(), base.rework(), base.remakes(),
                firstPass.inspected(), firstPass.passedFirst(), base.actualMinutes(), base.standardMinutes(),
                base.fastScans(), base.ngQty(), base.attributedDefects(), base.finishedLenses(), base.produced());
    }

    private static List<QcInspectorRow> qcInspectors(List<QcCount> current, List<QcCount> previous) {
        var currentById = groupBy(current, QcCount::employeeId);
        var previousById = groupBy(previous, QcCount::employeeId);

        return union(currentById, previousById).stream().map(id -> {
            QcCount sample = currentById.containsKey(id) ? currentById.get(id).get(0) : previousById.get(id).get(0);
            return new QcInspectorRow(id, sample.employeeCode(), sample.fullName(),
                    qcFigures(currentById.getOrDefault(id, List.of())),
                    qcFigures(previousById.getOrDefault(id, List.of())));
        }).toList();
    }

    private static QcFigures qcFigures(List<QcCount> rows) {
        long qc1 = 0;
        long qc2 = 0;
        long passed = 0;
        long failed = 0;

        for (QcCount row : rows) {
            if ("QC1".equals(row.checkpoint())) {
                qc1 += row.count();
            } else {
                qc2 += row.count();
            }

            if ("PASS".equals(row.result())) {
                passed += row.count();
            } else {
                failed += row.count();
            }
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
    public PageResponse<SourceRow> getSources(ProductionSourceFilter filter, Pageable pageable) {
        int size = pageable.getPageSize();
        long offset = pageable.getOffset();
        List<StageRun> runs;
        long total;

        if ("produced".equalsIgnoreCase(filter.getMetric())) {
            // Counts lenses that passed QC2 whatever the stage and employee filter, so its records are inspections.
            runs = production.producedLensRows(filter.getFrom(), filter.getTo(), size, offset);
            total = overview.produced(filter.getFrom(), filter.getTo(), null);
        } else {
            runs = production.sourceRuns(filter.getFrom(), filter.getTo(), filter.getStageId(), filter.getEmployeeId(),
                    filter.getMetric(), size, offset);
            total = production.countSourceRuns(filter.getFrom(), filter.getTo(), filter.getStageId(),
                    filter.getEmployeeId(), filter.getMetric());
        }

        return new PageResponse<>(runs.stream().map(ProductionStatisticsServiceImpl::source).toList(),
                pageable.getPageNumber(), size, total, (int) Math.ceilDiv(total, (long) size), offset + size >= total);
    }

    private static SourceRow source(StageRun run) {
        OutputGroup group = WorkerOutputRules.group(run);
        return new SourceRow(run.id(), run.jobNo(), run.orderCode(),
                stage(run.stageId(), run.stageNo(), run.stageName()), run.fullName(), run.startedAt(),
                run.completedAt(), run.quantity(), run.batchCode(), run.qcResult(), run.status(), run.ngQty(),
                group == OutputGroup.REMAKE, WorkerOutputRules.fast(run), WorkerOutputRules.minutes(run),
                run.standardMinutes(), group.name());
    }

    private static StageRef stage(Long id, Integer stageNo, String name) {
        return new StageRef(id, "STAGE_" + stageNo, name, stageNo);
    }

    // ---- Excel (UC-AC-12)

    /**
     * UC-AC-12: the statistics being viewed as .xlsx. Figures and the comparison follow the AC-13 screen: counts show
     * the difference and the % change ("New" when the comparison is 0), rates (defect rate, first-pass yield, time
     * against standard, in %) show the difference in points only. First-pass yield is attributed only at the total
     * (TOTAL row).
     */
    @Override
    @Transactional
    public byte[] export(ProductionStatisticsFilter filter) {
        if (production.countRuns(filter.getFrom(), filter.getTo(), filter.getStageId(),
                filter.getEmployeeId()) > MAX_EXPORT_SOURCE_ROWS) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }

        List<StageRun> runs = production.productionRows(filter.getFrom(), filter.getTo(), filter.getStageId(),
                filter.getEmployeeId());
        ProductionStatisticsResponse stats = statistics(filter, runs);

        if (runs.isEmpty() && stats.employees().isEmpty()) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }

        List<SourceRow> sources = runs.stream().map(ProductionStatisticsServiceImpl::source).toList();
        byte[] file;

        try {
            file = exporter.export(ProductionStatisticsWorkbook.sheets(filter, stats, sources));
        } catch (RuntimeException e) {
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED);
        }

        // Written once the file exists, so a failed export leaves no event.
        authEventRepository.save(AuthEvent.builder().userId(SecurityUtils.getCurrentUserId().orElse(null))
                .eventType(AuthEventType.EXPORT).detail(eventDetail(filter, sources.size())).build());
        return file;
    }

    private static String eventDetail(ProductionStatisticsFilter filter, int rows) {
        return "Export PRODUCTION_STATISTICS; periodType=" + Objects.requireNonNullElse(filter.getPeriodType(), "-")
                + "; period=" + filter.getFrom() + ".." + filter.getTo()
                + "; comparisonType=" + Objects.requireNonNullElse(filter.getComparisonType(), "-")
                + "; comparison=" + filter.getCompareFrom() + ".." + filter.getCompareTo()
                + "; stageId=" + Objects.requireNonNullElse(filter.getStageId(), ProductionStatisticsWorkbook.ALL)
                + "; employeeId=" + Objects.requireNonNullElse(filter.getEmployeeId(), ProductionStatisticsWorkbook.ALL)
                + "; rows=" + rows;
    }
}
