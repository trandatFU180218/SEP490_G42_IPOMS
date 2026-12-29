package vn.ipoms.service.report.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.response.report.StageStatisticsRow;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsRow;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.report.ProductionReportRepository;
import vn.ipoms.repository.report.ReportRows.AttributedDefects;
import vn.ipoms.repository.report.ReportRows.StageRun;

/**
 * UC-LL-11 View worker statistics: output, NG, attributed defects, defect rate and average minutes per worker and
 * per stage. Stages: 30 Blocking (no. 1), 10 Surface (no. 3), 20 Coating (no. 5).
 */
@ExtendWith(MockitoExtension.class)
class WorkerStatisticsServiceImplTest {

    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_31 = LocalDate.of(2026, 12, 31);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 10, 8, 0);

    @Mock
    private ProductionReportRepository production;
    @Mock
    private ProductionStageRepository productionStageRepository;

    @InjectMocks
    private WorkerStatisticsServiceImpl service;

    private void givenStages() {
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(
                ProductionStage.builder().id(30L).stageNo(1).name("Blocking").build(),
                ProductionStage.builder().id(10L).stageNo(3).name("Surface").build(),
                ProductionStage.builder().id(20L).stageNo(5).name("Coating").build()));
    }

    /** A stage record of worker 7 "Nguyen Van A" on JOB J-{id}. */
    private static StageRun run(long id, long stageId, String status, boolean rework, String attempt, int quantity,
            int ngQty, boolean flagged, LocalDateTime start, LocalDateTime end) {
        return new StageRun(id, 7L, "W007", "Nguyen Van A", stageId, null, null, false, status, rework, start, end,
                ngQty, flagged, "J-" + id, attempt, "RX-" + id, null, null, quantity, 20);
    }

    private static StageRun finished(long id, long stageId, int quantity, int minutes) {
        return run(id, stageId, "FINISHED", false, "ORIGINAL", quantity, 0, false, T0, T0.plusMinutes(minutes));
    }

    private static ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    @Test
    @DisplayName("UTC001 getStatistics: a start date after the end date is refused")
    void utc001StartAfterEnd() {
        assertThat(errorOf(() -> service.getStatistics(DEC_31, DEC_1))).isEqualTo(ErrorCode.INVALID_DATE_RANGE);
        verifyNoInteractions(production, productionStageRepository);
    }

    @Test
    @DisplayName("UTC002 getStatistics: a range longer than 12 months is refused")
    void utc002RangeTooLong() {
        LocalDate from = LocalDate.of(2026, 1, 1);

        assertThat(errorOf(() -> service.getStatistics(from, LocalDate.of(2027, 1, 2))))
                .isEqualTo(ErrorCode.REPORT_RANGE_TOO_LONG);
        verifyNoInteractions(production, productionStageRepository);
    }

    @Test
    @DisplayName("UTC003 getStatistics: a range of exactly 12 months is allowed")
    void utc003RangeOfTwelveMonths() {
        givenStages();

        WorkerStatisticsResponse stats = service.getStatistics(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1));

        assertThat(stats.getFrom()).isEqualTo("2026-01-01");
        assertThat(stats.getTo()).isEqualTo("2027-01-01");
    }

    @Test
    @DisplayName("UTC004 getStatistics: a one-day range without records lists every stage with zero figures")
    void utc004OneDayWithoutRecords() {
        givenStages();

        WorkerStatisticsResponse stats = service.getStatistics(DEC_1, DEC_1);

        assertThat(stats.getTotalOutput()).isZero();
        assertThat(stats.getTotalNg()).isZero();
        assertThat(stats.getTotalAttributedDefects()).isZero();
        assertThat(stats.getAvgMinutesPerLens()).isNull();
        assertThat(stats.getWorkers()).isEmpty();
        assertThat(stats.getStages()).extracting(row -> row.getStage().getStageCode())
                .containsExactly("STAGE_1", "STAGE_3", "STAGE_5");
        assertThat(stats.getStages()).extracting(StageStatisticsRow::getOutput).containsExactly(0, 0, 0);
    }

    @Test
    @DisplayName("UTC005 getStatistics: output by group, NG, fast finishes, defect rate and average minutes of "
            + "finished records with both times, per worker and per stage")
    void utc005WorkerFigures() {
        givenStages();
        when(production.productionRows(DEC_1, DEC_31, null, null)).thenReturn(List.of(
                run(1, 10, "FINISHED", false, "ORIGINAL", 2, 0, true, T0, T0.plusMinutes(30)),
                run(2, 10, "FINISHED", true, "ORIGINAL", 1, 0, false, T0, T0.plusMinutes(20)),
                run(3, 20, "FINISHED", false, "REMAKE", 2, 0, false, T0, T0.plusMinutes(40)),
                run(4, 10, "STOPPED", false, "ORIGINAL", 2, 1, false, T0, T0.plusMinutes(90)),
                run(5, 10, "FINISHED", false, "ORIGINAL", 2, 0, false, null, T0),
                run(6, 10, "FINISHED", false, "ORIGINAL", 2, 0, false, T0, null)));
        when(production.attributedDefectRows(DEC_1, DEC_31, null, null)).thenReturn(List.of(
                new AttributedDefects(7L, "W007", "Nguyen Van A", 10L, 3, "Surface", false, 1)));

        WorkerStatisticsResponse stats = service.getStatistics(DEC_1, DEC_31);

        assertThat(stats.getTotalOutput()).isEqualTo(9);
        assertThat(stats.getTotalNg()).isEqualTo(1);
        assertThat(stats.getTotalAttributedDefects()).isEqualTo(1);
        assertThat(stats.getAvgMinutesPerLens()).isEqualTo(30.0);
        WorkerStatisticsRow worker = stats.getWorkers().get(0);
        assertThat(stats.getWorkers()).hasSize(1);
        assertThat(worker.getEmployeeId()).isEqualTo(7L);
        assertThat(worker.getEmployeeCode()).isEqualTo("W007");
        assertThat(worker.getName()).isEqualTo("Nguyen Van A");
        assertThat(worker.getOutput()).isEqualTo(9);
        assertThat(worker.getOriginalQty()).isEqualTo(6);
        assertThat(worker.getReworkQty()).isEqualTo(1);
        assertThat(worker.getRemakeQty()).isEqualTo(2);
        assertThat(worker.getNgQty()).isEqualTo(1);
        assertThat(worker.getAttributedDefects()).isEqualTo(1);
        assertThat(worker.getDefectRate()).isCloseTo(1.0 / 9, within(1e-9));
        assertThat(worker.getAvgMinutesPerLens()).isEqualTo(30.0);
        assertThat(worker.getFastFlagCount()).isEqualTo(1);
        List<StageStatisticsRow> stages = stats.getStages();
        assertThat(stages).extracting(StageStatisticsRow::getOutput).containsExactly(0, 7, 2);
        assertThat(stages).extracting(StageStatisticsRow::getNgQty).containsExactly(0, 1, 0);
        assertThat(stages.get(1).getStage().getId()).isEqualTo(10L);
        assertThat(stages.get(1).getStage().getStageName()).isEqualTo("Surface");
        assertThat(stages.get(1).getStage().getStageNo()).isEqualTo(3);
        assertThat(stages.get(1).getStage().getSeqNo()).isEqualTo(3);
    }

    @Test
    @DisplayName("UTC006 getStatistics: a worker with only attributed defects or only a stopped record has a row "
            + "without defect rate and average minutes")
    void utc006WorkersWithoutOutput() {
        givenStages();
        StageRun stopped = new StageRun(8L, 8L, "W008", "Tran Thi B", 10L, 3, "Surface", false, "STOPPED", false,
                T0, T0.plusMinutes(10), 2, false, "J-8", "ORIGINAL", "RX-8", null, null, 2, 20);
        when(production.productionRows(any(), any(), any(), any())).thenReturn(List.of(finished(1, 10, 2, 30),
                stopped));
        when(production.attributedDefectRows(any(), any(), any(), any())).thenReturn(List.of(
                new AttributedDefects(9L, "W009", "Le Van C", 10L, 3, "Surface", false, 2)));

        WorkerStatisticsResponse stats = service.getStatistics(DEC_1, DEC_31);

        assertThat(stats.getWorkers()).extracting(WorkerStatisticsRow::getEmployeeId).containsExactly(7L, 8L, 9L);
        assertThat(stats.getTotalAttributedDefects()).isEqualTo(2);
        assertThat(stats.getTotalNg()).isEqualTo(2);
        WorkerStatisticsRow onlyStopped = stats.getWorkers().get(1);
        assertThat(onlyStopped.getName()).isEqualTo("Tran Thi B");
        assertThat(onlyStopped.getOutput()).isZero();
        assertThat(onlyStopped.getNgQty()).isEqualTo(2);
        assertThat(onlyStopped.getDefectRate()).isNull();
        assertThat(onlyStopped.getAvgMinutesPerLens()).isNull();
        WorkerStatisticsRow onlyDefects = stats.getWorkers().get(2);
        assertThat(onlyDefects.getEmployeeCode()).isEqualTo("W009");
        assertThat(onlyDefects.getName()).isEqualTo("Le Van C");
        assertThat(onlyDefects.getAttributedDefects()).isEqualTo(2);
        assertThat(onlyDefects.getOutput()).isZero();
        assertThat(onlyDefects.getDefectRate()).isNull();
        assertThat(onlyDefects.getAvgMinutesPerLens()).isNull();
        assertThat(stats.getWorkers().get(0).getDefectRate()).isZero();
    }
}
