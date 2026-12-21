package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Rules of the report module beside the figures: empty exports, date ranges, listed workers and catalog services. */
class ReportRulesTest extends ReportMySqlTest {

    /** UC-DR-05 Exc 2.1 (MSG-AC-30), for a tile, a chart with fixed items (8 defect groups) and each screen. */
    @ParameterizedTest
    @CsvSource({"overview,lenses", "overview,defectGroup", "overview,defectMonth", "products,row", "blanks,blanks", "rx-technical,orders"})
    void dashboardExportWithoutDataIsRefused(String screen, String metric) {
        String path = "/dashboard/" + screen + "/export?" + NOVEMBER + "&metric=" + metric;
        assertThat(body(path, 422).get("code").asText()).isEqualTo("EXPORT_NO_DATA");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM auth_event", Long.class)).isZero();
    }

    /** Ten lenses without a defect: the rate of the month is 0 %, which is data to export. */
    @Test
    void dashboardExportOfAZeroRateIsAllowed() {
        for (int i = 1; i <= 5; i++) {
            data.produced(data.job(data.pair("RX-" + i, ReportTestData.SV, "IN_PROCESS", "2026-11-01"), null, "RL",
                    ReportTestData.BLANK_SV, "2026-11-02"), "2026-11-04");
        }
        assertThat(call("/dashboard/overview/export?" + NOVEMBER + "&metric=defectMonth").getStatus()).isEqualTo(200);
    }

    /** UC-LL-11 Exc 5.2 and MSG-CM-39; exactly 12 months is allowed. */
    @Test
    void workerStatisticsCheckTheDateRange() {
        String path = "/reports/worker-statistics?from=%s&to=%s";
        assertThat(body(path.formatted("2026-11-30", "2026-11-01"), 400).get("code").asText()).isEqualTo("INVALID_DATE_RANGE");
        assertThat(body(path.formatted("2025-11-30", "2026-12-01"), 400).get("code").asText()).isEqualTo("REPORT_RANGE_TOO_LONG");
        body(path.formatted("2025-11-30", "2026-11-30"), 200);
    }

    /** Newest first; runs finished in the same second keep one order, so the pages neither repeat nor skip a record. */
    @Test
    void productionSourcePagesAreStable() {
        long job = data.job(data.pair("RX-1", ReportTestData.SV, "IN_PROCESS", "2026-11-01"), null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        long oldest = data.run(job, 1, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, false, 20, "2026-11-03T10:00");
        long second = data.run(job, 2, ReportTestData.WORKER_2, "BOTH", "FINISHED", false, 0, false, 20, "2026-11-04T10:00");
        long third = data.run(job, 3, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, false, 20, "2026-11-04T10:00");

        StringBuilder order = new StringBuilder();
        for (int page = 0; page < 3; page++) {
            JsonNode result = data("/reports/production-statistics/sources?from=2026-11-01&to=2026-11-30&metric=output&size=1&page=" + page);
            assertThat(result.get("totalElements").asInt()).isEqualTo(3);
            order.append(result.at("/content/0/id").asLong()).append(' ');
        }
        assertThat(order.toString()).isEqualTo(third + " " + second + " " + oldest + " ");
        // The stages of an employee follow the production order, not the time of the last run.
        JsonNode stages = data("/reports/production-statistics?" + NOVEMBER).at("/employees/0/stages");
        assertThat(stages.at("/0/stage/seqNo").asInt()).isEqualTo(1);
        assertThat(stages.at("/1/stage/seqNo").asInt()).isEqualTo(3);
    }

    /** The source query repeats the group rules of WorkerOutputRules in SQL: every group must list the lenses of its figure. */
    @Test
    void sourceRecordsFollowTheOutputGroups() {
        var pair = data.pair("RX-1", ReportTestData.SV, "IN_PROCESS", "2026-11-01");
        long job = data.job(pair, null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        data.run(job, 1, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, true, 5, "2026-11-03T10:00");
        data.run(job, 2, ReportTestData.WORKER_1, "R", "FINISHED", true, 0, false, 20, "2026-11-04T10:00");
        data.run(job, 2, ReportTestData.WORKER_1, "BOTH", "STOPPED", false, 1, true, 20, "2026-11-04T09:00");
        long remake = data.job(pair, job, "L", ReportTestData.BLANK_SV, "2026-11-05");
        data.run(remake, 1, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, false, 20, "2026-11-06T10:00");
        data.run(remake, 2, ReportTestData.WORKER_1, "L", "FINISHED", true, 0, false, 20, "2026-11-07T10:00");

        JsonNode figures = data("/reports/production-statistics?" + NOVEMBER).at("/totals/current");
        for (String metric : new String[] {"original", "rework", "remakes"}) {
            JsonNode sources = data("/reports/production-statistics/sources?from=2026-11-01&to=2026-11-30&metric=" + metric);
            int lenses = 0;
            for (JsonNode row : sources.get("content")) lenses += row.get("quantity").asInt();
            assertThat(lenses).as(metric).isEqualTo(figures.get(metric).asInt()).isPositive();
        }
        assertThat(data("/reports/production-statistics/sources?from=2026-11-01&to=2026-11-30&metric=fast")
                .get("totalElements").asInt()).isEqualTo(1);
        assertThat(data("/reports/production-statistics/sources?from=2026-11-01&to=2026-11-30&metric=ng")
                .get("totalElements").asInt()).isEqualTo(1);
    }

    /** Worker Two did no stage in November but is responsible for 1 defect: a row of its own on both screens. */
    @Test
    void workerWithOnlyDefectsHasARow() {
        long job = data.job(data.pair("RX-1", ReportTestData.SV, "IN_PROCESS", "2026-11-01"), null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        data.run(job, 1, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, false, 20, "2026-11-03T10:00");
        data.defect(job, "R", 1, ReportTestData.WORKER_2, 2, "2026-11-05");

        JsonNode workers = data("/reports/worker-statistics?from=2026-11-01&to=2026-11-30");
        assertThat(texts(workers.get("workers"), "employeeCode")).containsExactlyInAnyOrder("W01", "W02");
        assertThat(valueOf(workers.get("workers"), "employeeCode", "W02", "attributedDefects")).isEqualTo(1);
        assertThat(valueOf(workers.get("workers"), "employeeCode", "W02", "output")).isZero();
        assertThat(workers.get("totalAttributedDefects").asInt()).isEqualTo(1);

        JsonNode employees = data("/reports/production-statistics?" + NOVEMBER).get("employees");
        assertThat(texts(employees, "employeeCode")).containsExactlyInAnyOrder("W01", "W02");
        JsonNode second = employees.get(1);
        assertThat(second.get("name").asText()).isEqualTo("Worker Two");
        assertThat(second.at("/stages/0/stage/stageCode").asText()).isEqualTo("STAGE_2");
        assertThat(second.at("/stages/0/current/attributedDefects").asInt()).isEqualTo(1);
    }

    /**
     * GBR-DR-07, per order. RX-1: both eyes over the limit and charged. RX-2: over the limit, not charged. RX-3: mirror.
     * RX-4: Blue Relax on a photochromic lens. RX-5: the same service on a lens that is not photochromic.
     */
    @Test
    void surchargeAndSpecialCoatingsFollowTheServicesOfTheOrder() {
        var charged = data.pair("RX-1", ReportTestData.SV, "PENDING", "2026-11-03");
        data.eye(charged.right(), "over_limit=1");
        data.eye(charged.left(), "over_limit=1");
        data.service(charged, ReportTestData.OVER_SPEC, 275000);
        data.eye(data.pair("RX-2", ReportTestData.SV, "PENDING", "2026-11-03").right(), "over_limit=1");
        data.service(data.pair("RX-3", ReportTestData.SV, "PENDING", "2026-11-03"), ReportTestData.MIRROR, 1500000);
        data.service(data.pair("RX-4", ReportTestData.PHOTOCHROMIC, "PENDING", "2026-11-03"), ReportTestData.BLUE_RELAX, 500000);
        data.service(data.pair("RX-5", ReportTestData.SV, "PENDING", "2026-11-03"), ReportTestData.BLUE_RELAX, 500000);

        JsonNode rx = data("/dashboard/rx-technical?" + NOVEMBER);
        assertThat(rx.at("/overSpec/orders/current").asInt()).isEqualTo(2);
        assertThat(rx.at("/overSpec/surchargeOrders/current").asInt()).isEqualTo(1);
        assertThat(texts(rx.get("specialCoatings"), "key")).containsExactly("MIRROR", "BLUE_RELAX_PHOTOCHROMIC", "POLARIZED");
        for (int i = 0; i < 2; i++) {
            JsonNode coating = rx.at("/specialCoatings/" + i);
            assertThat(coating.at("/orders/current").asInt()).isEqualTo(1);
            JsonNode sources = data("/dashboard/sources?screen=rx-technical&from=2026-11-01&to=2026-11-30&metric=" + coating.get("key").asText());
            assertThat(texts(sources.get("content"), "orderCode")).containsOnly("MIRROR".equals(coating.get("key").asText()) ? "RX-3" : "RX-4");
        }
    }
}
