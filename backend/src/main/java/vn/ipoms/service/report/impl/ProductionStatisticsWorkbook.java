package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.Figures;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.SourceRow;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.StageRow;
import vn.ipoms.infrastructure.excel.ExcelExporter.WorkbookSheet;
import vn.ipoms.security.SecurityUtils;

/** The sheets of the production statistics file (UC-AC-12): filters, compared figures and source records. */
final class ProductionStatisticsWorkbook {

    static final String ALL = "All";
    /**
     * Figures of the Summary sheet in the column order of the AC-13 table; each gets period, comparison, difference, %
     * change. Shared figures carry the names of Worker Statistics (ĐX-24): Output (lenses), NG, Attributed defects,
     * Abnormally fast.
     */
    private static final List<String> SUMMARY_FIGURES = List.of("Output (lenses)", "Original", "Rework", "Remake",
            "Coating batches", "NG", "Attributed defects", "Defect rate (%)", "First-pass QC yield (%)",
            "Time vs standard (%)", "Abnormally fast");

    private ProductionStatisticsWorkbook() {
    }

    static List<WorkbookSheet> sheets(ProductionStatisticsFilter filter, ProductionStatisticsResponse stats,
            List<SourceRow> sources) {
        return List.of(
                new WorkbookSheet("Metadata", List.of("Field", "Value"), metadata(filter, stats, sources.size())),
                new WorkbookSheet("Summary", summaryHeaders(), summary(stats)),
                new WorkbookSheet("Details", List.of("JOB number", "Order code", "Stage code", "Stage", "Employee",
                        "Finish time", "Lenses", "Output group", "QC result", "Status", "NG", "Actual minutes",
                        "Standard minutes", "Abnormally fast"),
                        sources.stream().map(ProductionStatisticsWorkbook::detailRow).toList()));
    }

    private static List<List<Object>> metadata(ProductionStatisticsFilter filter, ProductionStatisticsResponse stats,
            int rows) {
        String stage = filter.getStageId() == null ? ALL : stats.employees().stream()
                .flatMap(employee -> employee.stages().stream()).map(StageRow::stage)
                .filter(ref -> filter.getStageId().equals(ref.id())).findFirst()
                .map(ref -> ref.stageName() + " (id " + ref.id() + ")").orElse("id " + filter.getStageId());
        String employee = filter.getEmployeeId() == null ? ALL : stats.employees().stream()
                .filter(row -> filter.getEmployeeId().equals(row.employeeId())).findFirst()
                .map(row -> row.name() + " (" + row.employeeCode() + ")").orElse("id " + filter.getEmployeeId());

        return List.of(
                List.of("Exported by", SecurityUtils.getCurrentUsername()
                        .orElse(String.valueOf(SecurityUtils.getCurrentUserId().orElse(null)))),
                List.of("Exported at", LocalDateTime.now()),
                List.of("Period type", Objects.requireNonNullElse(filter.getPeriodType(), "-")),
                List.of("Period from", filter.getFrom()),
                List.of("Period to", filter.getTo()),
                List.of("Comparison type", Objects.requireNonNullElse(filter.getComparisonType(), "-")),
                List.of("Comparison from", filter.getCompareFrom()),
                List.of("Comparison to", filter.getCompareTo()),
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
        rows.add(summaryRow("TOTAL", "All employees", null, null, "LENS", stats.totals().current(), stats.totals()
                .previous()));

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

    /**
     * One Summary row: 4 cells per figure of SUMMARY_FIGURES; output is always in lenses, batches have their own
     * figure.
     */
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
        addRate(row, rate(current.qcPassedFirst(), current.qcInspected()),
                rate(previous.qcPassedFirst(), previous.qcInspected()));
        addRate(row, rate(current.actualMinutes(), current.standardMinutes()),
                rate(previous.actualMinutes(), previous.standardMinutes()));
        addCount(row, current.fastScans(), previous.fastScans());

        return row;
    }

    /** Count: difference and % change; "New" when the comparison is 0 and the period is not (AC-13, GBR-AC-12). */
    private static void addCount(List<Object> row, long current, long previous) {
        Object change;
        if (current == 0 && previous == 0) {
            change = null;
        } else if (previous == 0) {
            change = "New";
        } else {
            change = BigDecimal.valueOf(current - previous).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(Math.abs(previous)), 1, RoundingMode.HALF_UP);
        }

        row.addAll(Arrays.asList(current, previous, current - previous, change));
    }

    /**
     * Rate in %: difference in points, no % change (as on the AC-13 screen); empty when there is nothing to compute
     * from.
     */
    private static void addRate(List<Object> row, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current == null || previous == null ? null : current.subtract(previous);
        row.addAll(Arrays.asList(current, previous, difference, null));
    }

    /**
     * numerator / denominator × 100 to 1 decimal (defect rate, first-pass yield, time against standard), null without a
     * denominator.
     */
    private static BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }

        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }
}
