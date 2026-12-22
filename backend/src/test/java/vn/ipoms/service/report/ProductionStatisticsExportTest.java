package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductionReportRepository;
import vn.ipoms.repository.report.ReportRows.FirstPass;
import vn.ipoms.repository.report.ReportRows.StageRun;
import vn.ipoms.service.report.impl.ProductionStatisticsServiceImpl;

/** UC-AC-12 / GBR-AC-12: no data → MSG-AC-30, file failure → MSG-AC-32, Summary comparison as on AC-13, audited export. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductionStatisticsExportTest {
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1), TO = LocalDate.of(2026, 11, 30);
    private static final LocalDate COMPARE_FROM = LocalDate.of(2026, 10, 1), COMPARE_TO = LocalDate.of(2026, 10, 31);

    @Mock private ProductionReportRepository production;
    @Mock private OverviewReportRepository overview;
    @Mock private ExcelExporter exporter;
    @Mock private AuthEventRepository authEventRepository;

    @InjectMocks private ProductionStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        when(production.qcFirstPass(any(), any())).thenReturn(new FirstPass(10, 9));
        when(production.qcRows(any(), any())).thenReturn(List.of());
        when(production.productionRows(eq(COMPARE_FROM), eq(COMPARE_TO), any(), any())).thenReturn(List.of());
    }

    @Test
    void noDataRaisesExportNoDataWithoutFile() {
        when(production.productionRows(eq(FROM), eq(TO), any(), any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.export(filter()))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode()).isEqualTo(ErrorCode.EXPORT_NO_DATA);
        verify(exporter, never()).export(anyList());
        verify(authEventRepository, never()).save(any());
    }

    /** The limit is checked with a count, before any record is loaded. */
    @Test
    void tooManyRecordsAreRefusedBeforeLoading() {
        when(production.countRuns(eq(FROM), eq(TO), any(), any())).thenReturn(50_001L);

        assertThatThrownBy(() -> service.export(filter()))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode()).isEqualTo(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        verify(production, never()).productionRows(any(), any(), any(), any());
    }

    @Test
    void fileFailureRaisesExportFileCreationFailedAndLeavesNoEvent() {
        when(production.productionRows(eq(FROM), eq(TO), any(), any())).thenReturn(List.of(row()));
        when(exporter.export(anyList())).thenThrow(new AppException(ErrorCode.EXCEL_PROCESSING_ERROR));

        assertThatThrownBy(() -> service.export(filter()))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode()).isEqualTo(ErrorCode.EXPORT_FILE_CREATION_FAILED);
        verify(authEventRepository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void summaryComparesEveryFigureAndTheEventKeepsTheFilters() {
        when(production.productionRows(eq(FROM), eq(TO), any(), any())).thenReturn(List.of(row()));
        when(exporter.export(anyList())).thenReturn(new byte[] {1});

        service.export(filter());

        ArgumentCaptor<List<ExcelExporter.WorkbookSheet>> sheets = ArgumentCaptor.forClass(List.class);
        verify(exporter).export(sheets.capture());
        assertThat(sheets.getValue()).extracting(ExcelExporter.WorkbookSheet::name).containsExactly("Metadata", "Summary", "Details");

        ExcelExporter.WorkbookSheet summary = sheets.getValue().get(1);
        assertThat(summary.headers()).hasSize(5 + 11 * 4);
        // Shared figures carry the Worker Statistics names (ĐX-24).
        assertThat(summary.headers()).contains("Output (lenses) - period", "Original - period", "Rework - period",
                "Remake - period", "NG - period", "Attributed defects - period", "Abnormally fast - period");
        List<Object> total = summary.rows().get(0);
        // TOTAL: first-pass yield 9 / 10 = 90.0 % in both periods → 0 points, no % change for a rate.
        int yield = 5 + 8 * 4;
        assertThat(total.get(yield).toString()).isEqualTo("90.0");
        assertThat(total.get(yield + 2).toString()).isEqualTo("0.0");
        assertThat(total.get(yield + 3)).isNull();
        List<Object> employee = summary.rows().get(1);
        // Output 5 against 0 → difference 5, % change "New".
        assertThat(employee.subList(5, 9)).containsExactly(5L, 0L, 5L, "New");
        // The record is original work: Original 5, Rework 0, Remake 0.
        assertThat(employee.subList(9, 13)).containsExactly(5L, 0L, 5L, "New");
        assertThat(employee.get(13)).isEqualTo(0L);
        assertThat(employee.get(17)).isEqualTo(0L);
        // Defect rate: 2 NG over 5 finished + 2 NG = 28.6 %; no comparison base → no difference, no % change.
        assertThat(employee.subList(5 + 7 * 4, 5 + 8 * 4)).containsExactly(new java.math.BigDecimal("28.6"), null, null, null);

        List<List<Object>> metadata = sheets.getValue().get(0).rows();
        assertThat(metadata).anySatisfy(line -> assertThat(line).containsExactly("Period type", "MONTH"));
        assertThat(metadata).anySatisfy(line -> assertThat(line).containsExactly("Employee", "All"));

        ArgumentCaptor<AuthEvent> event = ArgumentCaptor.forClass(AuthEvent.class);
        verify(authEventRepository).save(event.capture());
        assertThat(event.getValue().getDetail()).contains("Export PRODUCTION_STATISTICS", "periodType=MONTH",
                "comparisonType=PREVIOUS", "stageId=All", "employeeId=All", "rows=1");
    }

    private static ProductionStatisticsFilter filter() {
        ProductionStatisticsFilter filter = new ProductionStatisticsFilter();
        filter.setFrom(FROM);
        filter.setTo(TO);
        filter.setCompareFrom(COMPARE_FROM);
        filter.setCompareTo(COMPARE_TO);
        filter.setPeriodType("MONTH");
        filter.setComparisonType("PREVIOUS");
        return filter;
    }

    /** One finished stage record of 5 lenses. */
    private static StageRun row() {
        return new StageRun(1, 3L, "EMP3", "Worker Three", 2L, 2, "Surface", false, "FINISHED", false,
                LocalDateTime.of(2026, 11, 3, 8, 0), LocalDateTime.of(2026, 11, 3, 8, 30), 2, false, "JOB-1", "ORIGINAL", "RX-1",
                null, null, 5, 10);
    }
}
