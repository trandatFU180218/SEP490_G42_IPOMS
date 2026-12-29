package vn.ipoms.service.report.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.ProductionSourceFilter;
import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.EmployeeRow;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.Figures;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse.SourceRow;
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
import vn.ipoms.security.UserPrincipal;

/**
 * UC-AC-13 View production statistics (with the source records behind a figure) and UC-AC-12 Export production
 * statistics. Current period: December 2026, compared with November 2026. Stages: 30 Blocking (seq 1), 10 Surface
 * (seq 3), 20 Coating (seq 5, batch stage).
 */
@ExtendWith(MockitoExtension.class)
class ProductionStatisticsServiceImplTest {

    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_31 = LocalDate.of(2026, 12, 31);
    private static final LocalDate NOV_1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate NOV_30 = LocalDate.of(2026, 11, 30);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 10, 8, 0);
    private static final byte[] EXCEL = {1, 2, 3};
    private static final Map<Long, Object[]> STAGES = Map.of(
            10L, new Object[] {3, "Surface", false},
            20L, new Object[] {5, "Coating", true},
            30L, new Object[] {1, "Blocking", false});
    private static final Map<Long, String[]> WORKERS = Map.of(
            7L, new String[] {"W007", "Nguyen Van A"},
            8L, new String[] {"W008", "Tran Thi B"},
            9L, new String[] {"W009", "Le Van C"},
            10L, new String[] {"W010", "Pham Thi D"});

    @Mock
    private ProductionReportRepository production;
    @Mock
    private OverviewReportRepository overview;
    @Mock
    private ExcelExporter exporter;
    @Mock
    private AuthEventRepository authEventRepository;

    @InjectMocks
    private ProductionStatisticsServiceImpl service;

    @BeforeEach
    void signIn() {
        var principal = UserPrincipal.builder().id(5L).username("accountant").authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    /** A stage record; by default worker 7, stage 10, FINISHED original work on 2 lenses, 30 minutes, standard 20. */
    private static final class Run {
        private final long id;
        private long worker = 7L;
        private long stage = 10L;
        private String status = "FINISHED";
        private boolean rework;
        private String attempt = "ORIGINAL";
        private int quantity = 2;
        private int ngQty;
        private boolean flagged;
        private String batchCode;
        private String qcResult;
        private Integer standard = 20;
        private LocalDateTime start = T0;
        private LocalDateTime end = T0.plusMinutes(30);

        private Run(long id) {
            this.id = id;
        }

        Run worker(long value) {
            worker = value;
            return this;
        }

        Run stage(long value) {
            stage = value;
            return this;
        }

        Run status(String value) {
            status = value;
            return this;
        }

        Run rework() {
            rework = true;
            return this;
        }

        Run attempt(String value) {
            attempt = value;
            return this;
        }

        Run quantity(int value) {
            quantity = value;
            return this;
        }

        Run ngQty(int value) {
            ngQty = value;
            return this;
        }

        Run flagged() {
            flagged = true;
            return this;
        }

        Run batchCode(String value) {
            batchCode = value;
            return this;
        }

        Run qcResult(String value) {
            qcResult = value;
            return this;
        }

        Run standard(Integer value) {
            standard = value;
            return this;
        }

        Run start(LocalDateTime value) {
            start = value;
            return this;
        }

        StageRun build() {
            Object[] stageInfo = STAGES.get(stage);
            String[] workerInfo = WORKERS.get(worker);
            return new StageRun(id, worker, workerInfo[0], workerInfo[1], stage, (Integer) stageInfo[0],
                    (String) stageInfo[1], (Boolean) stageInfo[2], status, rework, start, end, ngQty, flagged,
                    "J-" + id, attempt, "RX-" + id, batchCode, qcResult, quantity, standard);
        }
    }

    private static Run run(long id) {
        return new Run(id);
    }

    private static AttributedDefects defects(long worker, long stage, long count) {
        Object[] stageInfo = STAGES.get(stage);
        String[] workerInfo = WORKERS.get(worker);
        return new AttributedDefects(worker, workerInfo[0], workerInfo[1], stage, (Integer) stageInfo[0],
                (String) stageInfo[1], (Boolean) stageInfo[2], count);
    }

    private static ProductionStatisticsFilter filter() {
        var filter = new ProductionStatisticsFilter();
        filter.setFrom(DEC_1);
        filter.setTo(DEC_31);
        filter.setCompareFrom(NOV_1);
        filter.setCompareTo(NOV_30);
        return filter;
    }

    private void givenRuns(LocalDate from, StageRun... runs) {
        when(production.productionRows(eq(from), any(), any(), any())).thenReturn(List.of(runs));
    }

    private void givenDefects(LocalDate from, AttributedDefects... rows) {
        when(production.attributedDefectRows(eq(from), any(), any(), any())).thenReturn(List.of(rows));
    }

    private void givenNoFirstPass() {
        when(production.qcFirstPass(any(), any())).thenReturn(new FirstPass(0, 0));
    }

    private static EmployeeRow employee(ProductionStatisticsResponse stats, long id) {
        return stats.employees().stream().filter(row -> row.employeeId() == id).findFirst().orElseThrow();
    }

    private static ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    // ---- getStatistics

    @Test
    @DisplayName("UTC001 getStatistics: a period without any record gives zero figures and no comparison data")
    void utc001EmptyPeriod() {
        givenNoFirstPass();

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        assertThat(stats.period()).isEqualTo(new ProductionStatisticsResponse.Period(DEC_1, DEC_31));
        assertThat(stats.comparison()).isEqualTo(new ProductionStatisticsResponse.Period(NOV_1, NOV_30));
        assertThat(stats.comparisonHasData()).isFalse();
        assertThat(stats.totals().current()).isEqualTo(Figures.zero());
        assertThat(stats.totals().previous()).isEqualTo(Figures.zero());
        assertThat(stats.employees()).isEmpty();
        assertThat(stats.qcInspectors()).isEmpty();
    }

    @Test
    @DisplayName("UTC002 getStatistics: finished lenses are split into original, rework and remake; "
            + "NG, fast finishes, minutes and first-pass yield are added up")
    void utc002OutputGroups() {
        givenRuns(DEC_1,
                run(1).flagged().build(),
                run(2).rework().quantity(1).build(),
                run(3).attempt("REMAKE").build(),
                run(4).attempt("WARRANTY_REMAKE").build(),
                run(5).status("STOPPED").ngQty(1).flagged().build());
        givenNoFirstPass();
        when(production.qcFirstPass(DEC_1, DEC_31)).thenReturn(new FirstPass(10, 8));
        when(overview.produced(DEC_1, DEC_31, null)).thenReturn(5L);

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        Figures total = stats.totals().current();
        assertThat(total.lenses()).isEqualTo(7);
        assertThat(total.original()).isEqualTo(2);
        assertThat(total.rework()).isEqualTo(1);
        assertThat(total.remakes()).isEqualTo(4);
        assertThat(total.finishedLenses()).isEqualTo(3);
        assertThat(total.ngQty()).isEqualTo(1);
        assertThat(total.fastScans()).isEqualTo(1);
        assertThat(total.actualMinutes()).isEqualTo(120);
        assertThat(total.standardMinutes()).isEqualTo(140);
        assertThat(total.produced()).isEqualTo(5);
        assertThat(total.qcInspected()).isEqualTo(10);
        assertThat(total.qcPassedFirst()).isEqualTo(8);
        Figures workerFigures = employee(stats, 7).current();
        assertThat(workerFigures.lenses()).isEqualTo(7);
        assertThat(workerFigures.produced()).isZero();
        assertThat(workerFigures.qcInspected()).isZero();
    }

    @Test
    @DisplayName("UTC003 getStatistics: a batch counts once, batch stages take the standard per run, "
            + "lens stages per lens (at least 1); stages are sorted by sequence")
    void utc003BatchAndStandardMinutes() {
        givenRuns(DEC_1,
                run(1).stage(20).batchCode("B-01").standard(45).build(),
                run(2).stage(20).batchCode("B-01").standard(45).build(),
                run(3).stage(20).standard(45).build(),
                run(4).stage(20).batchCode("B-02").status("STOPPED").build(),
                run(5).stage(30).quantity(0).start(null).build(),
                run(6).stage(10).batchCode("B-09").build());
        givenNoFirstPass();

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        Figures total = stats.totals().current();
        assertThat(total.batches()).isEqualTo(1);
        assertThat(total.lenses()).isEqualTo(8);
        assertThat(total.standardMinutes()).isEqualTo(195);
        assertThat(total.actualMinutes()).isEqualTo(120);
        List<StageRow> stages = employee(stats, 7).stages();
        assertThat(stages).extracting(row -> row.stage().stageCode())
                .containsExactly("STAGE_1", "STAGE_3", "STAGE_5");
        assertThat(stages).extracting(StageRow::unit).containsExactly("LENS", "LENS", "BATCH");
        assertThat(stages.get(2).current().batches()).isEqualTo(1);
        assertThat(stages.get(2).current().lenses()).isEqualTo(6);
        assertThat(stages.get(2).stage().stageName()).isEqualTo("Coating");
    }

    @Test
    @DisplayName("UTC004 getStatistics: an employee who worked only in the comparison period is listed "
            + "with zero current figures")
    void utc004ComparisonPeriod() {
        givenRuns(DEC_1, run(1).build());
        givenRuns(NOV_1, run(11).quantity(1).build(), run(12).worker(8).stage(20).build());
        givenNoFirstPass();

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        assertThat(stats.comparisonHasData()).isTrue();
        assertThat(stats.totals().previous().lenses()).isEqualTo(3);
        assertThat(stats.employees()).extracting(EmployeeRow::employeeId).containsExactly(7L, 8L);
        assertThat(employee(stats, 7).previous().lenses()).isEqualTo(1);
        EmployeeRow onlyBefore = employee(stats, 8);
        assertThat(onlyBefore.employeeCode()).isEqualTo("W008");
        assertThat(onlyBefore.name()).isEqualTo("Tran Thi B");
        assertThat(onlyBefore.current()).isEqualTo(Figures.zero());
        assertThat(onlyBefore.previous().lenses()).isEqualTo(2);
        assertThat(onlyBefore.stages()).singleElement().satisfies(row -> {
            assertThat(row.unit()).isEqualTo("BATCH");
            assertThat(row.stage().stageName()).isEqualTo("Coating");
        });
    }

    @Test
    @DisplayName("UTC005 getStatistics: lenses produced in the comparison period alone count as comparison data")
    void utc005ComparisonHasOnlyProducedLenses() {
        givenNoFirstPass();
        when(overview.produced(any(), any(), any())).thenReturn(0L);
        when(overview.produced(NOV_1, NOV_30, null)).thenReturn(4L);

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        assertThat(stats.comparisonHasData()).isTrue();
        assertThat(stats.totals().previous().produced()).isEqualTo(4);
    }

    @Test
    @DisplayName("UTC006 getStatistics: employees and stages with only attributed defects are listed "
            + "after those with stage records")
    void utc006AttributedDefectsOnly() {
        givenRuns(DEC_1, run(1).build());
        givenRuns(NOV_1, run(11).worker(8).build());
        givenDefects(DEC_1, defects(9, 10, 2), defects(7, 30, 1));
        givenDefects(NOV_1, defects(10, 20, 3));
        givenNoFirstPass();

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        assertThat(stats.employees()).extracting(EmployeeRow::employeeId).containsExactly(7L, 8L, 9L, 10L);
        assertThat(stats.totals().current().attributedDefects()).isEqualTo(3);
        EmployeeRow current = employee(stats, 9);
        assertThat(current.employeeCode()).isEqualTo("W009");
        assertThat(current.name()).isEqualTo("Le Van C");
        assertThat(current.current().attributedDefects()).isEqualTo(2);
        assertThat(current.stages()).singleElement().satisfies(row -> {
            assertThat(row.stage().stageCode()).isEqualTo("STAGE_3");
            assertThat(row.unit()).isEqualTo("LENS");
        });
        EmployeeRow previous = employee(stats, 10);
        assertThat(previous.name()).isEqualTo("Pham Thi D");
        assertThat(previous.previous().attributedDefects()).isEqualTo(3);
        assertThat(previous.stages()).singleElement().satisfies(row -> {
            assertThat(row.stage().stageName()).isEqualTo("Coating");
            assertThat(row.unit()).isEqualTo("BATCH");
        });
        assertThat(employee(stats, 7).stages()).extracting(row -> row.stage().stageName())
                .containsExactly("Blocking", "Surface");
    }

    @Test
    @DisplayName("UTC007 getStatistics: QC counts per inspector are split by checkpoint and by result")
    void utc007QcInspectors() {
        givenNoFirstPass();
        when(production.qcRows(DEC_1, DEC_31)).thenReturn(List.of(
                new QcCount(41, "Q041", "Hoang QC", "QC1", "PASS", 5),
                new QcCount(41, "Q041", "Hoang QC", "QC1", "FAIL", 1),
                new QcCount(41, "Q041", "Hoang QC", "QC2", "PASS", 3)));
        when(production.qcRows(NOV_1, NOV_30)).thenReturn(List.of(
                new QcCount(41, "Q041", "Hoang QC", "QC2", "FAIL", 2),
                new QcCount(42, "Q042", "Vu QC", "QC1", "PASS", 4)));

        ProductionStatisticsResponse stats = service.getStatistics(filter());

        assertThat(stats.qcInspectors()).hasSize(2);
        var first = stats.qcInspectors().get(0);
        assertThat(first.employeeCode()).isEqualTo("Q041");
        assertThat(first.current()).isEqualTo(new ProductionStatisticsResponse.QcFigures(6, 3, 8, 1));
        assertThat(first.previous()).isEqualTo(new ProductionStatisticsResponse.QcFigures(0, 2, 0, 2));
        var second = stats.qcInspectors().get(1);
        assertThat(second.employeeId()).isEqualTo(42L);
        assertThat(second.name()).isEqualTo("Vu QC");
        assertThat(second.current()).isEqualTo(new ProductionStatisticsResponse.QcFigures(0, 0, 0, 0));
        assertThat(second.previous()).isEqualTo(new ProductionStatisticsResponse.QcFigures(4, 0, 4, 0));
    }

    // ---- getSources

    private static ProductionSourceFilter sourceFilter(String metric) {
        var filter = new ProductionSourceFilter();
        filter.setFrom(DEC_1);
        filter.setTo(DEC_31);
        filter.setMetric(metric);
        filter.setStageId(10L);
        filter.setEmployeeId(7L);
        return filter;
    }

    @Test
    @DisplayName("UTC008 getSources: the produced figure lists lenses that passed QC2, whatever the stage and "
            + "employee filter")
    void utc008ProducedSources() {
        when(production.producedLensRows(DEC_1, DEC_31, 20, 0L))
                .thenReturn(List.of(run(1).qcResult("PASS").build()));
        when(overview.produced(DEC_1, DEC_31, null)).thenReturn(1L);

        PageResponse<SourceRow> page = service.getSources(sourceFilter("PRODUCED"), PageRequest.of(0, 20));

        assertThat(page.content()).singleElement().satisfies(row -> {
            assertThat(row.jobNo()).isEqualTo("J-1");
            assertThat(row.orderCode()).isEqualTo("RX-1");
            assertThat(row.qcResult()).isEqualTo("PASS");
            assertThat(row.employeeName()).isEqualTo("Nguyen Van A");
            assertThat(row.outputGroup()).isEqualTo("ORIGINAL");
            assertThat(row.remake()).isFalse();
        });
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(page.last()).isTrue();
        verify(production, never()).sourceRuns(any(), any(), any(), any(), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("UTC009 getSources: another figure lists the stage records of the stage and employee filter")
    void utc009MetricSources() {
        when(production.sourceRuns(DEC_1, DEC_31, 10L, 7L, "remake", 20, 20L)).thenReturn(List.of(
                run(3).attempt("REMAKE").flagged().batchCode("B-01").ngQty(1).build()));
        when(production.countSourceRuns(DEC_1, DEC_31, 10L, 7L, "remake")).thenReturn(45L);

        PageResponse<SourceRow> page = service.getSources(sourceFilter("remake"), PageRequest.of(1, 20));

        assertThat(page.content()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(3L);
            assertThat(row.stage()).isEqualTo(new ProductionStatisticsResponse.StageRef(10L, "STAGE_3", "Surface", 3));
            assertThat(row.remake()).isTrue();
            assertThat(row.outputGroup()).isEqualTo("REMAKE");
            assertThat(row.fast()).isTrue();
            assertThat(row.actualMinutes()).isEqualTo(30);
            assertThat(row.standardMinutes()).isEqualTo(20);
            assertThat(row.batchCode()).isEqualTo("B-01");
            assertThat(row.ngQty()).isEqualTo(1);
            assertThat(row.status()).isEqualTo("FINISHED");
            assertThat(row.quantity()).isEqualTo(2);
        });
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(45);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.last()).isFalse();
        verify(production, never()).producedLensRows(any(), any(), anyInt(), anyLong());
    }

    @Test
    @DisplayName("UTC010 getSources: the page that ends exactly at the total is the last page")
    void utc010LastPageBoundary() {
        when(production.countSourceRuns(DEC_1, DEC_31, 10L, 7L, null)).thenReturn(40L);

        PageResponse<SourceRow> page = service.getSources(sourceFilter(null), PageRequest.of(1, 20));

        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.last()).isTrue();
    }

    // ---- export

    @Test
    @DisplayName("UTC011 export: more than 50,000 stage records are refused")
    void utc011ExportLimitExceeded() {
        when(production.countRuns(DEC_1, DEC_31, null, null)).thenReturn(50_001L);

        assertThat(errorOf(() -> service.export(filter()))).isEqualTo(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        verify(production, never()).productionRows(any(), any(), any(), any());
        verifyNoInteractions(exporter, authEventRepository);
    }

    @Test
    @DisplayName("UTC012 export: the file is made and the export is logged with the filter and the row count")
    void utc012ExportSuccess() {
        var filter = filter();
        filter.setStageId(10L);
        filter.setEmployeeId(7L);
        filter.setPeriodType("MONTH");
        filter.setComparisonType("PREVIOUS_PERIOD");
        when(production.countRuns(DEC_1, DEC_31, 10L, 7L)).thenReturn(2L);
        givenRuns(DEC_1, run(1).build(), run(2).build());
        givenNoFirstPass();
        when(exporter.export(anyList())).thenReturn(EXCEL);

        assertThat(service.export(filter)).isSameAs(EXCEL);

        var event = ArgumentCaptor.forClass(AuthEvent.class);
        verify(authEventRepository).save(event.capture());
        assertThat(event.getValue().getUserId()).isEqualTo(5L);
        assertThat(event.getValue().getEventType()).isEqualTo(AuthEventType.EXPORT);
        assertThat(event.getValue().getDetail()).isEqualTo("Export PRODUCTION_STATISTICS; periodType=MONTH; "
                + "period=2026-12-01..2026-12-31; comparisonType=PREVIOUS_PERIOD; comparison=2026-11-01..2026-11-30; "
                + "stageId=10; employeeId=7; rows=2");
    }

    @Test
    @DisplayName("UTC013 export: exactly 50,000 stage records are allowed; an empty filter is logged as All")
    void utc013ExportAtLimitWithoutFilter() {
        SecurityContextHolder.clearContext();
        when(production.countRuns(DEC_1, DEC_31, null, null)).thenReturn(50_000L);
        givenRuns(DEC_1, run(1).build());
        givenNoFirstPass();
        when(exporter.export(anyList())).thenReturn(EXCEL);

        assertThat(service.export(filter())).isSameAs(EXCEL);

        var event = ArgumentCaptor.forClass(AuthEvent.class);
        verify(authEventRepository).save(event.capture());
        assertThat(event.getValue().getUserId()).isNull();
        assertThat(event.getValue().getDetail()).isEqualTo("Export PRODUCTION_STATISTICS; periodType=-; "
                + "period=2026-12-01..2026-12-31; comparisonType=-; comparison=2026-11-01..2026-11-30; "
                + "stageId=All; employeeId=All; rows=1");
    }

    @Test
    @DisplayName("UTC014 export: a selection without stage records or employees is refused")
    void utc014ExportNoData() {
        givenNoFirstPass();

        assertThat(errorOf(() -> service.export(filter()))).isEqualTo(ErrorCode.EXPORT_NO_DATA);
        verifyNoInteractions(exporter, authEventRepository);
    }

    @Test
    @DisplayName("UTC015 export: a selection with only attributed defects is exported without detail rows")
    void utc015ExportDefectsOnly() {
        givenDefects(DEC_1, defects(9, 10, 2));
        givenNoFirstPass();
        when(exporter.export(anyList())).thenReturn(EXCEL);

        assertThat(service.export(filter())).isSameAs(EXCEL);

        var event = ArgumentCaptor.forClass(AuthEvent.class);
        verify(authEventRepository).save(event.capture());
        assertThat(event.getValue().getDetail()).endsWith("rows=0");
    }

    @Test
    @DisplayName("UTC016 export: a failure while making the file is reported and no export is logged")
    void utc016ExportFileFailure() {
        givenRuns(DEC_1, run(1).build());
        givenNoFirstPass();
        when(exporter.export(anyList())).thenThrow(new IllegalStateException("disk full"));

        assertThat(errorOf(() -> service.export(filter()))).isEqualTo(ErrorCode.EXPORT_FILE_CREATION_FAILED);
        verify(authEventRepository, never()).save(any());
    }
}
