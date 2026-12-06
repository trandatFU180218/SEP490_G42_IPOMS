package vn.ipoms.repository.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

@ExtendWith(MockitoExtension.class)
class AnalyticsRepositoryTest {

    @Mock
    private NamedParameterJdbcTemplate jdbc;

    @InjectMocks
    private AnalyticsRepository repository;

    @Test
    void successfulRevenueExcludesDispatchFailedWarrantyAndCancellation() {
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource("jdbc:h2:mem:revenue", "sa", "");
        try (var connection = dataSource.getConnection()) {
            var sql = new org.springframework.jdbc.core.JdbcTemplate(
                    new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
            sql.execute("CREATE TABLE order_status (id BIGINT PRIMARY KEY, code VARCHAR(30))");
            sql.execute("CREATE TABLE rx_order (id BIGINT PRIMARY KEY, order_status_id BIGINT,"
                    + " order_code VARCHAR(30), total_amount DECIMAL(15,0), warranty_request_id BIGINT)");
            sql.execute("CREATE TABLE warranty_request (id BIGINT PRIMARY KEY, warranty_result VARCHAR(20))");
            sql.execute("INSERT INTO warranty_request VALUES (1,'FREE'), (2,'CHARGEABLE')");
            sql.execute("CREATE TABLE order_item (id BIGINT PRIMARY KEY, rx_order_id BIGINT)");
            sql.execute("CREATE TABLE delivery (id BIGINT PRIMARY KEY, delivered_at TIMESTAMP, status VARCHAR(20))");
            sql.execute("CREATE TABLE delivery_item (delivery_id BIGINT, order_item_id BIGINT)");
            sql.execute("""
                    INSERT INTO order_status VALUES (10,'ON_DELIVERING'), (11,'SUCCESS_DELIVERY'),
                        (12,'FAIL_DELIVERY'), (14,'CANCELLED')
                    """);
            sql.execute("""
                    INSERT INTO rx_order VALUES (1,11,'RX-1',100,NULL), (2,10,'RX-2',200,NULL),
                        (3,12,'RX-3',300,NULL), (4,11,'RX-1-BH',400,1), (5,14,'RX-5',500,NULL),
                        (6,11,'RX-6',600,NULL), (7,11,'RX-1-BH2',700,2)
                    """);
            sql.execute("INSERT INTO order_item SELECT id,id FROM rx_order");
            sql.execute("""
                    INSERT INTO delivery VALUES
                        (1,TIMESTAMP '2026-11-30 19:00:00','SUCCESS'),
                        (2,TIMESTAMP '2026-11-30 19:00:00','ON_DELIVERING'),
                        (3,TIMESTAMP '2026-11-30 19:00:00','FAILED'),
                        (4,TIMESTAMP '2026-11-30 19:00:00','SUCCESS'),
                        (5,TIMESTAMP '2026-11-30 19:00:00','SUCCESS'),
                        (6,TIMESTAMP '2026-12-01 00:00:00','SUCCESS'),
                        (7,TIMESTAMP '2026-11-30 22:00:00','SUCCESS'),
                        (8,TIMESTAMP '2026-11-30 10:00:00','SUCCESS')
                    """);
            sql.execute("INSERT INTO delivery_item VALUES (1,1),(2,2),(3,3),(4,4),(5,5),(6,6),(7,1),(8,7)");
            var actual = new AnalyticsRepository(new NamedParameterJdbcTemplate(sql));
            // RX-1 (100) and the chargeable warranty order RX-1-BH2 (700) count; the free RX-1-BH (400) does not.
            assertThat(actual.revenue(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null))
                    .isEqualByComparingTo("800");
        } catch (java.sql.SQLException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void revenueUsesSuccessfulShipmentAndIncludesEntireLastDay() {
        when(jdbc.queryForObject(anyString(), anyMap(), org.mockito.ArgumentMatchers.eq(BigDecimal.class)))
                .thenReturn(BigDecimal.TEN);
        var from = LocalDate.of(2026, 11, 1);
        var to = LocalDate.of(2026, 11, 30);
        assertThat(repository.revenue(from, to, null)).isEqualByComparingTo(BigDecimal.TEN);
        var sql = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> parameters = ArgumentCaptor.forClass(Map.class);
        verify(jdbc).queryForObject(sql.capture(), parameters.capture(), org.mockito.ArgumentMatchers.eq(BigDecimal.class));
        assertThat(sql.getValue()).contains("os.code='SUCCESS_DELIVERY'", "dv.status='SUCCESS'", "wr.warranty_result='CHARGEABLE'",
                ">= :from", "< :to").doesNotContain("BETWEEN", "o.delivered_date");
        assertThat(parameters.getValue()).containsEntry("from", from.atStartOfDay())
                .containsEntry("to", to.plusDays(1).atStartOfDay());
    }

    @Test
    void monthlyDefectsAggregatesInspectionsAndReportsIndependently() throws java.sql.SQLException {
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                "jdbc:h2:mem:monthly_defects", "sa", "");
        try (var connection = dataSource.getConnection()) {
            var sql = new org.springframework.jdbc.core.JdbcTemplate(
                    new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true));
            // H2 has no MySQL DATE_FORMAT. Use a test alias for the year/month key.
            sql.execute("""
                    CREATE ALIAS DATE_FORMAT AS $$
                    String monthKey(java.sql.Timestamp timestamp, String format) {
                        return java.time.YearMonth.from(timestamp.toLocalDateTime()).toString();
                    }
                    $$
                    """);
            sql.execute("CREATE TABLE lens_type (id BIGINT PRIMARY KEY, code VARCHAR(20))");
            sql.execute("CREATE TABLE lens_product (id BIGINT PRIMARY KEY, lens_type_id BIGINT)");
            sql.execute("CREATE TABLE order_item (id BIGINT PRIMARY KEY, lens_product_id BIGINT)");
            sql.execute("CREATE TABLE production_job (id BIGINT PRIMARY KEY, order_item_id BIGINT)");
            sql.execute("CREATE TABLE job_lens (id BIGINT PRIMARY KEY, production_job_id BIGINT)");
            sql.execute("CREATE TABLE qc_inspection (job_lens_id BIGINT, checkpoint VARCHAR(10),"
                    + " result VARCHAR(10), inspected_at TIMESTAMP)");
            sql.execute("CREATE TABLE defect_report (production_job_id BIGINT, eye VARCHAR(10), reported_at TIMESTAMP)");
            sql.execute("INSERT INTO lens_type VALUES (1,'SV'), (2,'BF')");
            sql.execute("INSERT INTO lens_product VALUES (1,1),(2,2)");
            sql.execute("INSERT INTO order_item VALUES (1,1),(2,2)");
            sql.execute("INSERT INTO production_job VALUES (1,1),(2,2)");
            sql.execute("INSERT INTO job_lens VALUES (1,1),(2,1),(3,2)");
            sql.execute("""
                    INSERT INTO qc_inspection VALUES
                        (1,'QC2','PASS', TIMESTAMP '2026-10-01 08:00:00'),
                        (1,'QC2','PASS', TIMESTAMP '2026-10-31 20:00:00'),
                        (2,'QC1','PASS', TIMESTAMP '2026-10-25 09:00:00'),
                        (2,'QC2','FAIL', TIMESTAMP '2026-10-26 09:00:00'),
                        (3,'QC2','PASS', TIMESTAMP '2026-10-31 21:00:00'),
                        (2,'QC2','PASS', TIMESTAMP '2026-11-30 23:59:59'),
                        (1,'QC2','PASS', TIMESTAMP '2026-12-01 00:00:00')
                    """);
            sql.execute("""
                    INSERT INTO defect_report VALUES
                        (1,'BOTH', TIMESTAMP '2026-10-02 09:00:00'),
                        (1,'R', TIMESTAMP '2026-10-31 22:00:00'),
                        (2,'BOTH', TIMESTAMP '2026-10-31 22:00:00'),
                        (1,'R', TIMESTAMP '2026-09-30 23:59:59'),
                        (1,'R', TIMESTAMP '2026-12-01 00:00:00')
                    """);

            var actual = new AnalyticsRepository(new NamedParameterJdbcTemplate(sql));
            var from = LocalDate.of(2026, 10, 1);
            var to = LocalDate.of(2026, 11, 30);
            assertThat(actual.monthlyDefects(from, to, "SV")).satisfiesExactly(
                    october -> assertMonth(october, "2026-10", 1, 3),
                    november -> assertMonth(november, "2026-11", 1, 0));
            assertThat(actual.monthlyDefects(from, to, null)).satisfiesExactly(
                    october -> assertMonth(october, "2026-10", 2, 5),
                    november -> assertMonth(november, "2026-11", 1, 0));
        }
    }

    private static void assertMonth(Map<String, Object> row, String month, long lenses, long defects) {
        assertThat(row.get("month")).isEqualTo(month);
        assertThat(((Number) row.get("lenses")).longValue()).isEqualTo(lenses);
        assertThat(((Number) row.get("defects")).longValue()).isEqualTo(defects);
    }

    @Test
    void smartThinUsesItsOwnMcompLimit() {
        when(jdbc.queryForList(anyString(), anyMap())).thenReturn(List.of());
        repository.rxRows(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "SV");
        var sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForList(sql.capture(), anyMap());
        assertThat(sql.getValue()).contains("tl.lens_design_id=lp.lens_design_id",
                "ABS(oe.sph)+ABS(COALESCE(oe.cyl,0))>tl.mcomp", "AS smart_thin_over");
    }

    @Test
    void dashboardSourcesAppliesClickedProductDimension() {
        when(jdbc.queryForList(anyString(), anyMap())).thenReturn(List.of());
        var query = new AnalyticsRepository.DashboardSourceQuery(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), "SV",
                "products", "row", "Smart Thin", "DESIGN", "INDEX", "COATING");

        repository.dashboardSources(query, 20, 0);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForList(sql.capture(), anyMap());
        assertThat(sql.getValue())
                .contains("JOIN defect_report dr")
                .contains("COALESCE(ld.name,'N/A')=:key")
                .contains("LIMIT :limit OFFSET :offset");
    }

    @Test
    void dashboardSourcesAppliesBlankRemakeRule() {
        when(jdbc.queryForList(anyString(), anyMap())).thenReturn(List.of());
        var query = new AnalyticsRepository.DashboardSourceQuery(
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null,
                "blanks", "remake", null, null, null, null);

        repository.dashboardSources(query, 50, 10);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForList(sql.capture(), anyMap());
        assertThat(sql.getValue())
                .contains("pj.approved_at >= :from")
                .contains("b.id IS NOT NULL AND pj.attempt_type='REMAKE'");
    }
}
