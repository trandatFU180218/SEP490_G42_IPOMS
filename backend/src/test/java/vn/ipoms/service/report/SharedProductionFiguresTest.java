package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.service.report.WorkerOutputRules.OutputGroup;
import vn.ipoms.service.report.impl.ProductionStatisticsServiceImpl;
import vn.ipoms.service.report.impl.WorkerStatisticsServiceImpl;

/**
 * Worker Statistics (Lab Leader) and Production Statistics (Accountant) give the same output, Original / Rework / Remake,
 * NG, attributed defects and abnormally fast count for the same worker and days.
 */
class SharedProductionFiguresTest {

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    @Test
    void eachRecordFallsInExactlyOneGroup() {
        assertThat(WorkerOutputRules.group(false, "ORIGINAL")).isEqualTo(OutputGroup.ORIGINAL);
        assertThat(WorkerOutputRules.group(true, "ORIGINAL")).isEqualTo(OutputGroup.REWORK);
        assertThat(WorkerOutputRules.group(false, "REMAKE")).isEqualTo(OutputGroup.REMAKE);
        assertThat(WorkerOutputRules.group(false, "WARRANTY_REMAKE")).isEqualTo(OutputGroup.REMAKE);
        // A Rework on a Remake JOB is a Rework: the stage is done again on the same (new) lens.
        assertThat(WorkerOutputRules.group(true, "REMAKE")).isEqualTo(OutputGroup.REWORK);
        assertThat(WorkerOutputRules.group(true, "WARRANTY_REMAKE")).isEqualTo(OutputGroup.REWORK);
    }

    @Test
    void bothScreensGiveTheSameSharedFigures() {
        List<Map<String, Object>> rows = List.of(
                row(1, 8, "FINISHED", false, "ORIGINAL", 2, 0, false),
                row(2, 8, "FINISHED", true, "ORIGINAL", 2, 0, false),      // Rework on the same lens
                row(3, 8, "FINISHED", false, "REMAKE", 1, 0, true),        // Remake, flagged fast
                row(4, 8, "FINISHED", false, "WARRANTY_REMAKE", 2, 0, false),
                row(5, 8, "STOPPED", false, "ORIGINAL", 2, 1, true),       // stopped by a defect report: NG only
                row(6, 9, "FINISHED", false, "ORIGINAL", 2, 0, true));
        List<Map<String, Object>> defects = List.of(
                new HashMap<>(Map.of("worker_id", 8L, "stage_id", 2L, "count", 2L)),
                new HashMap<>(Map.of("worker_id", 9L, "stage_id", 2L, "count", 1L)));
        AnalyticsRepository analytics = mock(AnalyticsRepository.class);
        when(analytics.productionRows(eq(FROM), eq(TO), isNull(), isNull())).thenReturn(rows);
        when(analytics.attributedDefectRows(eq(FROM), eq(TO), isNull(), isNull())).thenReturn(defects);
        when(analytics.qcFirstPass(any(), any())).thenReturn(Map.of("inspected", 0L, "passed_first", 0L));
        ProductionStageRepository stages = mock(ProductionStageRepository.class);
        when(stages.findAllByOrderByStageNoAsc()).thenReturn(List.of());

        var labLeader = new WorkerStatisticsServiceImpl(analytics, stages).getStatistics(FROM, TO);
        var accountant = new ProductionStatisticsServiceImpl(analytics, null, null).getStatistics(filter());

        var worker = labLeader.getWorkers().stream().filter(w -> w.getEmployeeId() == 8L).findFirst().orElseThrow();
        var employee = accountant.employees().stream().filter(e -> e.employeeId() == 8L).findFirst().orElseThrow().current();
        // Original 2 + Rework 2 + Remake (1 + 2, warranty included) = 7; the STOPPED record is not output.
        assertThat(worker.getOutput()).isEqualTo(7).isEqualTo((int) employee.lenses());
        assertThat(worker.getOriginalQty()).isEqualTo(2).isEqualTo((int) employee.original());
        assertThat(worker.getReworkQty()).isEqualTo(2).isEqualTo((int) employee.rework());
        assertThat(worker.getRemakeQty()).isEqualTo(3).isEqualTo((int) employee.remakes());
        assertThat(worker.getNgQty()).isEqualTo(1).isEqualTo((int) employee.ngQty());
        assertThat(worker.getAttributedDefects()).isEqualTo(2).isEqualTo((int) employee.attributedDefects());
        // Only the FINISHED flagged record: a flag on a STOPPED record is not a fast finish.
        assertThat(worker.getFastFlagCount()).isEqualTo(1).isEqualTo((int) employee.fastScans());

        var totals = accountant.totals().current();
        assertThat(labLeader.getTotalOutput()).isEqualTo(9).isEqualTo((int) totals.lenses());
        assertThat(labLeader.getTotalNg()).isEqualTo((int) totals.ngQty());
        assertThat(labLeader.getTotalAttributedDefects()).isEqualTo(3).isEqualTo((int) totals.attributedDefects());
    }

    /**
     * Both APIs read the period as [from 00:00, to + 1 day 00:00) in factory time: a record finished at 00:00 on the first
     * day and one at 23:59 on the last day are in; 00:00 the day after is out. Same for the defect report time.
     */
    @Test
    void periodIncludesTheWholeFirstAndLastDay() throws java.sql.SQLException {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:sharedFigures;MODE=MySQL", "sa", "");
        try (var connection = dataSource.getConnection()) {
            var sql = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
            sql.execute("CREATE TABLE production_stage (id BIGINT PRIMARY KEY, stage_no INT, name VARCHAR(40), is_batch BOOLEAN)");
            sql.execute("CREATE TABLE production_step (id BIGINT PRIMARY KEY, stage_id BIGINT, std_minutes INT, is_active INT)");
            sql.execute("CREATE TABLE rx_order (id BIGINT PRIMARY KEY, order_code VARCHAR(30))");
            sql.execute("CREATE TABLE order_item (id BIGINT PRIMARY KEY, rx_order_id BIGINT, pair_type VARCHAR(10), quantity INT)");
            sql.execute("CREATE TABLE production_job (id BIGINT PRIMARY KEY, order_item_id BIGINT, job_no VARCHAR(30), attempt_type VARCHAR(20))");
            sql.execute("CREATE TABLE job_lens (id BIGINT PRIMARY KEY, production_job_id BIGINT, order_eye_id BIGINT)");
            sql.execute("CREATE TABLE order_eye (id BIGINT PRIMARY KEY, side CHAR(1))");
            sql.execute("INSERT INTO order_eye VALUES (1,'R'), (2,'L')");
            sql.execute("CREATE TABLE qc_inspection (id BIGINT PRIMARY KEY, job_lens_id BIGINT, result VARCHAR(10), inspected_at TIMESTAMP)");
            sql.execute("CREATE TABLE employee (id BIGINT PRIMARY KEY, employee_code VARCHAR(20), full_name VARCHAR(50), user_id BIGINT)");
            sql.execute("CREATE TABLE role (id BIGINT PRIMARY KEY, code VARCHAR(30), base_role_id BIGINT)");
            sql.execute("CREATE TABLE user_role (user_id BIGINT, role_id BIGINT)");
            sql.execute("CREATE TABLE coating_batch (id BIGINT PRIMARY KEY, batch_code VARCHAR(20))");
            sql.execute("""
                    CREATE TABLE stage_execution (id BIGINT PRIMARY KEY, production_job_id BIGINT, stage_id BIGINT, worker_id BIGINT,
                        status VARCHAR(20), is_rework BOOLEAN, started_at TIMESTAMP, completed_at TIMESTAMP, ng_qty INT,
                        is_flagged BOOLEAN, coating_batch_id BIGINT, std_minutes_applied INT)""");
            sql.execute("""
                    CREATE TABLE defect_report (id BIGINT PRIMARY KEY, responsible_worker_id BIGINT, responsible_stage_id BIGINT,
                        reported_at TIMESTAMP)""");
            sql.execute("INSERT INTO production_stage VALUES (1,1,'Preparation',FALSE)");
            sql.execute("INSERT INTO rx_order VALUES (1,'RX-1')");
            sql.execute("INSERT INTO order_item VALUES (1,1,'PAIR',1)");
            sql.execute("INSERT INTO production_job VALUES (1,1,'JOB-1','ORIGINAL'), (2,1,'JOB-2','REMAKE')");
            // JOB-2 is a one-eye Remake: 1 lens, not the 2 of the PAIR order item.
            sql.execute("INSERT INTO job_lens VALUES (1,1,1), (2,1,2), (3,2,1)");
            // 8: seeded WORKER role; 10: custom role built on WORKER; 11: station-only worker with no web account;
            // 9: QC staff (base role QC) - left out of both screens.
            sql.execute("INSERT INTO role VALUES (7,'WORKER',NULL), (6,'QC',NULL), (20,'SENIOR_WORKER',7)");
            sql.execute("INSERT INTO employee VALUES (8,'worker','Demo WORKER',108), (9,'qc','Demo QC',109), (10,'senior','Senior',110), (11,'W02','Station only',NULL)");
            sql.execute("INSERT INTO user_role VALUES (108,7), (109,6), (110,20)");
            sql.execute("""
                    INSERT INTO stage_execution VALUES
                      (1,1,1,8,'FINISHED',FALSE,TIMESTAMP '2026-10-31 23:30:00',TIMESTAMP '2026-10-31 23:59:00',0,FALSE,NULL,15),
                      (2,1,1,8,'FINISHED',FALSE,TIMESTAMP '2026-10-31 23:50:00',TIMESTAMP '2026-11-01 00:00:00',0,FALSE,NULL,15),
                      (3,2,1,8,'FINISHED',FALSE,TIMESTAMP '2026-11-30 23:40:00',TIMESTAMP '2026-11-30 23:59:00',0,FALSE,NULL,15),
                      (4,1,1,8,'FINISHED',FALSE,TIMESTAMP '2026-11-30 23:50:00',TIMESTAMP '2026-12-01 00:00:00',0,FALSE,NULL,15),
                      (5,1,1,9,'FINISHED',FALSE,TIMESTAMP '2026-11-10 08:00:00',TIMESTAMP '2026-11-10 08:01:00',0,TRUE,NULL,30),
                      (6,1,1,10,'FINISHED',FALSE,TIMESTAMP '2026-11-10 09:00:00',TIMESTAMP '2026-11-10 09:20:00',0,FALSE,NULL,NULL),
                      (7,2,1,11,'FINISHED',FALSE,TIMESTAMP '2026-11-11 09:00:00',TIMESTAMP '2026-11-11 09:20:00',0,FALSE,NULL,20)""");
            sql.execute("ALTER TABLE stage_execution ADD COLUMN eye VARCHAR(4) DEFAULT 'BOTH' NOT NULL");
            // The step setup changed after the runs were completed: the report keeps the standard stored with each run.
            sql.execute("INSERT INTO production_step VALUES (1,1,99,1)");
            sql.execute("""
                    INSERT INTO defect_report VALUES (1,8,1,TIMESTAMP '2026-11-01 00:00:00'), (2,8,1,TIMESTAMP '2026-11-30 23:59:00'),
                      (3,8,1,TIMESTAMP '2026-12-01 00:00:00'), (4,8,1,TIMESTAMP '2026-10-31 23:59:00'),
                      (5,9,1,TIMESTAMP '2026-11-10 10:00:00')""");
            var analytics = new AnalyticsRepository(new NamedParameterJdbcTemplate(sql));

            var rows = analytics.productionRows(FROM, TO, null, null);
            // Run 5 belongs to a QC employee: not counted. Runs 6 (custom role on WORKER) and 7 (no web account) are.
            assertThat(rows).extracting(r -> ((Number) r.get("id")).longValue()).containsExactlyInAnyOrder(2L, 3L, 6L, 7L);
            assertThat(rows).extracting(r -> ((Number) r.get("quantity")).intValue()).containsExactlyInAnyOrder(2, 1, 2, 1);
            // Standard minutes come from the run (15, or 0 when none was stored), never from today's steps (99).
            assertThat(rows).extracting(r -> ((Number) r.get("standard_minutes")).intValue()).containsExactlyInAnyOrder(15, 15, 0, 20);
            var defects = analytics.attributedDefectRows(FROM, TO, null, null);
            assertThat(defects).singleElement().satisfies(r -> assertThat(((Number) r.get("count")).longValue()).isEqualTo(2));

            // T3: a Rework of the right eye of JOB-1, decided and done on 05/12, is a new row: November is unchanged
            // and the rework counts once, 1 lens (the eye reworked), in December only.
            var november = analytics.productionRows(FROM, TO, null, null);
            sql.execute("""
                    INSERT INTO stage_execution (id,production_job_id,stage_id,worker_id,status,is_rework,started_at,completed_at,
                        ng_qty,is_flagged,coating_batch_id,std_minutes_applied,eye)
                    VALUES (8,1,1,8,'FINISHED',TRUE,TIMESTAMP '2026-12-05 08:00:00',TIMESTAMP '2026-12-05 08:30:00',0,FALSE,NULL,15,'R')""");
            assertThat(analytics.productionRows(FROM, TO, null, null)).isEqualTo(november);
            var december = analytics.productionRows(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null, null);
            assertThat(december).filteredOn(r -> ((Number) r.get("id")).longValue() == 8L).singleElement().satisfies(r -> {
                assertThat(((Number) r.get("quantity")).intValue()).isEqualTo(1);
                assertThat(WorkerOutputRules.group(r)).isEqualTo(WorkerOutputRules.OutputGroup.REWORK);
            });
            assertThat(WorkerOutputRules.Shared.of(december, List.of()).rework()).isEqualTo(1);
        }
    }

    private static ProductionStatisticsFilter filter() {
        var filter = new ProductionStatisticsFilter();
        filter.setFrom(FROM);
        filter.setTo(TO);
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));
        return filter;
    }

    private static Map<String, Object> row(long id, long worker, String status, boolean rework, String attempt, int lenses,
            int ng, boolean flagged) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("worker_id", worker);
        row.put("employee_code", "W" + worker);
        row.put("full_name", "Worker " + worker);
        row.put("stage_id", 2L);
        row.put("stage_no", 2);
        row.put("stage_name", "Surface");
        row.put("is_batch", false);
        row.put("status", status);
        row.put("is_rework", rework);
        row.put("attempt_type", attempt);
        row.put("quantity", lenses);
        row.put("ng_qty", ng);
        row.put("is_flagged", flagged);
        row.put("started_at", LocalDateTime.of(2026, 11, 3, 8, 0));
        row.put("completed_at", LocalDateTime.of(2026, 11, 3, 8, 30));
        return row;
    }
}
