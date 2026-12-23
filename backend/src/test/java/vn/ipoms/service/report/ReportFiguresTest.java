package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import vn.ipoms.entity.enums.LensGroup;

/** Dashboard and production figures on small data sets; every expected number is worked out by hand in the test. */
class ReportFiguresTest extends ReportMySqlTest {

    private static final String PERIOD = "from=2026-11-01&to=2026-11-30";

    /** GBR-DR-04: only the eye with the Rework is defective, 1 of 4 lenses = 25 %, not the 2 lenses of its JOB (50 %). */
    @Test
    void alertCountsTheDefectiveLensNotTheWholeJob() {
        jdbc.update("""
                INSERT INTO system_parameter (id,param_key,param_value,value_type) VALUES
                  (901,'DASHBOARD_ALERT_PERCENT','30','DECIMAL'),(902,'DASHBOARD_ALERT_MIN_LENSES','4','INT')""");
        long first = producedPair("RX-1");
        producedPair("RX-2");
        data.decide(data.defect(first, "R", 1, null, 2, "2026-11-05"), "REWORK", "R", "2026-11-05");

        assertThat(overview().get("alerts")).isEmpty();

        jdbc.update("UPDATE system_parameter SET param_value='25' WHERE param_key='DASHBOARD_ALERT_PERCENT'");
        JsonNode alert = overview().get("alerts").get(0);
        assertThat(alert.get("lenses").asInt()).isEqualTo(4);
        assertThat(alert.get("defects").asInt()).isEqualTo(1);
        assertThat(drill("overview", "alert", "Standard|1.56")).isEqualTo(1);
    }

    /**
     * GBR-DR-03: 1 lens reworked twice + 1 lens claimed under warranty with a factory fault = 2 defective lenses. Reports
     * without a decision or cancelled, claims caused by the customer or not inspected yet and "-BH" orders do not count.
     */
    @Test
    void defectRateCountsLensesReworkedOrRemadeAndFactoryWarranty() {
        long job = producedPair("RX-1");
        data.decide(data.defect(job, "R", 1, null, 2, "2026-11-05"), "REWORK", "R", "2026-11-05");
        data.decide(data.defect(job, "R", 2, null, 2, "2026-11-06"), "REWORK", "R", "2026-11-06");
        data.defect(job, "L", 1, null, 2, "2026-11-07");
        var claimed = data.pair("RX-2", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-10-01");
        long claim = data.warranty(claimed, "L", 7, "FREE", "FACTORY", "2026-11-10");
        var customer = data.pair("RX-3", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-10-01");
        data.warranty(customer, "BOTH", 7, "CHARGEABLE", "CUSTOMER_USE", "2026-11-10");
        var waiting = data.pair("RX-4", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-10-01");
        data.warranty(waiting, "R", 7, null, null, "2026-11-10");
        var warrantyOrder = data.pair("RX-2-BH", ReportTestData.SV, "PENDING", "2026-11-12");
        jdbc.update("UPDATE rx_order SET warranty_request_id=? WHERE id=?", claim, warrantyOrder.order());
        long cancelled = data.job(data.pair("RX-5", ReportTestData.SV, "CANCELLED", "2026-10-01"), null, "RL", ReportTestData.BLANK_SV, "2026-10-02");
        data.decide(data.defect(cancelled, "BOTH", 1, null, 2, "2026-11-07"), "CANCELLED", "BOTH", "2026-11-07");

        JsonNode tiles = overview().get("tiles");
        assertThat(tiles.at("/defectiveLenses/current").asInt()).isEqualTo(2);
        assertThat(tiles.at("/lensesProduced/current").asInt()).isEqualTo(2);
        assertThat(drill("overview", "defects", null)).isEqualTo(2);

        // Products: same rule and same base (lenses produced), although nothing was delivered in the period.
        JsonNode products = data("/dashboard/products?" + NOVEMBER + "&attribute=DESIGN&heatX=DESIGN&heatY=INDEX");
        assertThat(valueOf(products.get("rows"), "value", "Standard", "defects")).isEqualTo(2);
        assertThat(valueOf(products.get("rows"), "value", "Standard", "lenses")).isEqualTo(2);
        assertThat(products.at("/heat/cells/0/defects").asInt()).isEqualTo(2);
        assertThat(drill("products", "row", "Standard&attribute=DESIGN")).isEqualTo(2);
    }

    /** GBR-DR-07: Draft, Returned and Cancelled orders are left out: 1 order, 2 eyes. */
    @Test
    void technicalStatisticsLeaveOutReturnedOrders() {
        data.pair("RX-1", ReportTestData.SV, "PENDING", "2026-11-03");
        data.pair("RX-2", ReportTestData.SV, "RETURNED", "2026-11-03");
        data.pair("RX-3", ReportTestData.SV, "CANCELLED", "2026-11-03");

        JsonNode rx = data("/dashboard/rx-technical?" + NOVEMBER);
        assertThat(rx.at("/orders/current").asInt()).isEqualTo(1);
        assertThat(rx.at("/eyes/current").asInt()).isEqualTo(2);
        assertThat(drill("rx-technical", "index", "1.56")).isEqualTo(2);
    }

    /**
     * UC-DR-04: tint and prism count orders; power counts eyes. RX-1 has prism 0.50 on both eyes and one tint: 1 order each.
     * RX-2 has 0.50 and 2.00: it counts once in both power groups.
     */
    @Test
    void tintAndPrismCountOrders() {
        var first = data.pair("RX-1", ReportTestData.SV, "PENDING", "2026-11-03");
        data.item(first, "tint_type='SOLID', tint_color='Gray', tint_density=50");
        data.eye(first.right(), "prism=0.5, prism_base_in=0.5");
        data.eye(first.left(), "prism=0.5, prism_base_in=0.5");
        var second = data.pair("RX-2", ReportTestData.SV, "PENDING", "2026-11-03");
        data.eye(second.right(), "prism=0.5, prism_base_in=0.5");
        data.eye(second.left(), "prism=2, prism_base_up=2");

        JsonNode rx = data("/dashboard/rx-technical?" + NOVEMBER);
        assertThat(valueOf(rx.at("/tint/byType"), "key", "SOLID", "count")).isEqualTo(1);
        assertThat(valueOf(rx.at("/tint/byDensity"), "key", "50", "count")).isEqualTo(1);
        assertThat(valueOf(rx.at("/prism/byPower"), "key", "0-1", "count")).isEqualTo(2);
        assertThat(valueOf(rx.at("/prism/byPower"), "key", "1-3", "count")).isEqualTo(1);
        assertThat(rx.at("/powerByIndex/0/ranges/MYOPIA_LIGHT").asInt()).isEqualTo(4);
    }

    /** The groups of the Pareto chart add up to the tile: Rework of both eyes in G1 (2) + Remake of one eye in G3 (1) = 3. */
    @Test
    void defectGroupsAddUpToTheDefectTile() {
        data.decide(data.defect(producedPair("RX-1"), "BOTH", 1, null, 2, "2026-11-05"), "REWORK", "BOTH", "2026-11-05");
        data.decide(data.defect(producedPair("RX-2"), "L", 3, null, 2, "2026-11-05"), "REMAKE", "L", "2026-11-05");

        JsonNode overview = overview();
        JsonNode groups = overview.get("defectGroups");
        List<String> codes = jdbc.queryForList("SELECT code FROM defect_group WHERE id IN (1,3) ORDER BY id", String.class);
        assertThat(valueOf(groups, "key", codes.get(0), "count")).isEqualTo(2);
        assertThat(valueOf(groups, "key", codes.get(1), "count")).isEqualTo(1);
        int sum = 0;
        for (JsonNode group : groups) sum += group.get("count").asInt();
        assertThat(sum).isEqualTo(3).isEqualTo(overview.at("/tiles/defectiveLenses/current").asInt());
        assertThat(drill("overview", "defectGroup", codes.get(0))).isEqualTo(2);
    }

    /** October has a Rework but no QC inspection: the month stays in the trend with 0 lenses and 1 defect. */
    @Test
    void trendKeepsMonthsWithDefectsButNoInspection() {
        long job = producedPair("RX-1");
        data.decide(data.defect(job, "R", 1, null, 2, "2026-10-20"), "REWORK", "R", "2026-10-20");

        JsonNode trend = data("/dashboard/overview?from=2026-10-01&to=2026-11-30&compareFrom=2026-08-01&compareTo=2026-09-30")
                .get("defectTrend");
        assertThat(texts(trend, "month")).containsExactly("2026-10", "2026-11");
        assertThat(trend.get(0).get("lenses").asInt()).isZero();
        assertThat(trend.get(0).get("defects").asInt()).isEqualTo(1);
        assertThat(trend.get(1).get("lenses").asInt()).isEqualTo(2);
        assertThat(trend.get(1).get("defects").asInt()).isZero();
    }

    /**
     * Lenses and defects are counted apart, whole days included and per lens group. October SV: lens R passes QC2 twice
     * (1 lens), R decided twice and L once (2 defects). BF: 1 lens, no defect. November SV: 1 lens. Out of range: 30/09, 01/12.
     */
    @Test
    void trendCountsWholeMonthsPerLensGroup() {
        long sv = data.job(data.pair("RX-1", ReportTestData.SV, "IN_PROCESS", "2026-09-01"), null, "RL", ReportTestData.BLANK_SV, "2026-09-02");
        long bf = data.job(data.pair("RX-2", ReportTestData.BF, "IN_PROCESS", "2026-09-01"), null, "R", ReportTestData.BLANK_FT, "2026-09-02");
        data.qc(sv, 'R', "QC2", "PASS", "2026-10-01T00:00");
        data.qc(sv, 'R', "QC2", "PASS", "2026-10-31T20:00");
        data.qc(sv, 'L', "QC2", "FAIL", "2026-10-26T09:00");
        data.qc(bf, 'R', "QC2", "PASS", "2026-10-31T21:00");
        data.qc(sv, 'L', "QC2", "PASS", "2026-11-30T23:59");
        data.qc(sv, 'R', "QC2", "PASS", "2026-12-01T00:00");
        data.decide(data.defect(sv, "BOTH", 1, null, 2, "2026-10-01"), "REWORK", "BOTH", "2026-10-01T00:00");
        data.decide(data.defect(sv, "R", 1, null, 2, "2026-10-31"), "REWORK", "R", "2026-10-31T23:59");
        data.decide(data.defect(sv, "R", 1, null, 2, "2026-09-30"), "REWORK", "R", "2026-09-30T23:59");
        data.decide(data.defect(sv, "R", 1, null, 2, "2026-12-01"), "REWORK", "R", "2026-12-01T00:00");

        String range = "/dashboard/overview?from=2026-10-01&to=2026-11-30&compareFrom=2026-08-01&compareTo=2026-09-30";
        assertThat(data(range).get("defectTrend").toString())
                .isEqualTo("[{\"month\":\"2026-10\",\"lenses\":2,\"defects\":2},{\"month\":\"2026-11\",\"lenses\":1,\"defects\":0}]");
        assertThat(data(range + "&lensGroup=SV").get("defectTrend").toString())
                .isEqualTo("[{\"month\":\"2026-10\",\"lenses\":1,\"defects\":2},{\"month\":\"2026-11\",\"lenses\":1,\"defects\":0}]");
    }

    /** Blanks without ADD are shown as SV, as in the export and the source list: 2 SV + 2 with ADD 2.00 = 4 used. */
    @Test
    void blanksWithoutAddAreShown() {
        producedPair("RX-1");
        data.job(data.pair("RX-2", ReportTestData.BF, "IN_PROCESS", "2026-11-02"), null, "RL", ReportTestData.BLANK_FT, "2026-11-02");

        JsonNode blanks = data("/dashboard/blanks?" + NOVEMBER);
        assertThat(blanks.at("/tiles/blanksUsed/current").asInt()).isEqualTo(4);
        assertThat(valueOf(blanks.get("byAdd"), "key", "SV", "count")).isEqualTo(2);
        assertThat(valueOf(blanks.get("byAdd"), "key", "2.00", "count")).isEqualTo(2);
        assertThat(drill("blanks", "add", "SV")).isEqualTo(2);
    }

    /**
     * GBR-DR-06: a new blank is lost by a Remake in production and by a warranty remake ("-BH" order) alike. 2 original
     * blanks + 1 Remake + 2 warranty = 5 used, 3 lost.
     */
    @Test
    void lostBlanksIncludeWarrantyRemakes() {
        var pair = data.pair("RX-1", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-11-01");
        long first = data.job(pair, null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        data.job(pair, first, "L", ReportTestData.BLANK_SV, "2026-11-03");
        long claim = data.warranty(pair, "BOTH", 7, "FREE", "FACTORY", "2026-11-10");
        data.warrantyJob(data.pair("RX-1-BH", ReportTestData.SV, "IN_PROCESS", "2026-11-12"), claim, "2026-11-13");

        JsonNode blanks = data("/dashboard/blanks?" + NOVEMBER);
        assertThat(blanks.at("/tiles/blanksUsed/current").asInt()).isEqualTo(5);
        assertThat(blanks.at("/tiles/remakeBlanks/current").asInt()).isEqualTo(3);
        assertThat(valueOf(blanks.get("lossByFamily"), "family", "1.56 / MR-8 / SV", "remake")).isEqualTo(3);
        assertThat(drill("blanks", "remake", null)).isEqualTo(3);
    }

    /** UC-AC-13 step 6.1: "produced" lists the lenses that passed QC2 (2), "time" only the FINISHED run behind the 40 minutes. */
    @Test
    void productionSourcesAreTheRecordsBehindTheFigure() {
        long job = producedPair("RX-1");
        long finished = data.run(job, 2, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, false, 40, "2026-11-05T10:00");
        data.run(job, 3, ReportTestData.WORKER_1, "BOTH", "STOPPED", false, 1, false, 90, "2026-11-06T10:00");

        JsonNode totals = data("/reports/production-statistics?" + NOVEMBER).at("/totals/current");
        assertThat(totals.get("produced").asInt()).isEqualTo(2);
        assertThat(totals.get("actualMinutes").asInt()).isEqualTo(40);

        JsonNode produced = sources("produced");
        assertThat(produced.get("totalElements").asInt()).isEqualTo(2);
        for (JsonNode row : produced.get("content")) {
            assertThat(row.get("jobNo").asText()).isEqualTo("J" + job);
            assertThat(row.get("quantity").asInt()).isEqualTo(1);
            assertThat(row.get("qcResult").asText()).isEqualTo("PASS");
        }
        JsonNode time = sources("time");
        assertThat(texts(time.get("content"), "id")).containsExactly(String.valueOf(finished));
    }

    /** GBR-DR-07: polarised lenses are recognised by the feature of the lens. RX-1 is polarised, RX-2 photochromic, RX-3 plain. */
    @Test
    void polarisedOrdersFollowTheFeatureOfTheLens() {
        data.pair("RX-1", ReportTestData.POLARISED, "PENDING", "2026-11-03");
        data.pair("RX-2", ReportTestData.PHOTOCHROMIC, "PENDING", "2026-11-03");
        data.pair("RX-3", ReportTestData.SV, "PENDING", "2026-11-03");

        JsonNode coatings = data("/dashboard/rx-technical?" + NOVEMBER).get("specialCoatings");
        assertThat(texts(coatings, "key")).containsExactly("MIRROR", "BLUE_RELAX_PHOTOCHROMIC", "POLARIZED");
        assertThat(coatings.at("/2/orders/current").asInt()).isEqualTo(1);
        // The source list shows both lenses of the one order.
        assertThat(texts(sourceRows("rx-technical", "POLARIZED", null), "orderCode")).containsExactly("RX-1", "RX-1");
        assertThat(call("/dashboard/rx-technical/export?" + NOVEMBER + "&metric=POLARIZED").getStatus()).isEqualTo(200);
    }

    /** FF PRO is the lens type PAL of the catalog: 2 FF PRO + 2 SV + 2 BF lenses = 6 produced, in the chart, filter and drill-down. */
    @Test
    void lensGroupsCoverTheWholeOutput() {
        producedPair("RX-1", ReportTestData.FF_PRO);
        producedPair("RX-2", ReportTestData.SV);
        producedPair("RX-3", ReportTestData.BF);

        JsonNode overview = overview();
        assertThat(overview.get("outputByGroup").toString())
                .isEqualTo("[{\"month\":\"2026-11\",\"FF_PRO\":2,\"SV\":2,\"BF\":2}]");
        assertThat(overview.at("/tiles/lensesProduced/current").asInt()).isEqualTo(6);
        for (String group : new String[] {"FF_PRO", "SV", "BF"}) {
            assertThat(data("/dashboard/overview?" + NOVEMBER + "&lensGroup=" + group).at("/tiles/lensesProduced/current").asInt())
                    .as(group).isEqualTo(2);
            assertThat(drill("overview", "month", "2026-11|" + group)).as(group).isEqualTo(2);
            assertThat(drill("overview", "lenses", null, "&lensGroup=" + group)).as(group).isEqualTo(2);
        }
        assertThat(data("/dashboard/rx-technical?" + NOVEMBER + "&lensGroup=FF_PRO").at("/orders/current").asInt()).isEqualTo(1);
        assertThat(data("/dashboard/blanks?" + NOVEMBER + "&lensGroup=FF_PRO").at("/tiles/blanksUsed/current").asInt()).isEqualTo(2);
    }

    /** Every lens type of the seeded catalog belongs to one of the three groups; a new type needs a decision first. */
    @Test
    void everyLensTypeHasAGroup() throws java.io.IOException {
        var seeded = new java.util.TreeSet<String>();
        try (var lines = java.nio.file.Files.lines(java.nio.file.Path.of("..", "docs", "db", "ipoms-data-demo.sql"))) {
            var type = java.util.regex.Pattern.compile("INSERT INTO `lens_type` .*VALUES \\(\\d+,'([^']+)'.*");
            lines.map(type::matcher).filter(java.util.regex.Matcher::matches).forEach(match -> seeded.add(match.group(1)));
        }
        assertThat(java.util.Arrays.stream(LensGroup.values()).map(LensGroup::getLensTypeCode))
                .doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(seeded);
    }

    /**
     * GBR-DR-03: warranty cases are the requests created in the period, whenever the order was delivered. 2 requests on SV
     * (order delivered in October), 1 on BF; the request of October does not count.
     */
    @Test
    void productWarrantyCasesAddUpToTheTile() {
        var sv = data.pair("RX-1", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-10-01");
        data.delivered(sv, "2026-10-10");
        data.warranty(sv, "R", 7, null, null, "2026-11-10");
        data.warranty(sv, "L", 7, null, null, "2026-11-11");
        var bf = data.pair("RX-2", ReportTestData.BF, "SUCCESS_DELIVERY", "2026-10-01");
        data.warranty(bf, "BOTH", 7, null, null, "2026-11-12");
        var before = data.pair("RX-3", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-11-01");
        data.delivered(before, "2026-11-05");
        data.warranty(before, "R", 7, null, null, "2026-10-31T23:59");

        JsonNode rows = data("/dashboard/products?" + NOVEMBER + "&attribute=LENS_TYPE").get("rows");
        assertThat(valueOf(rows, "value", "SV", "warrantyCases")).isEqualTo(2);
        assertThat(valueOf(rows, "value", "BF", "warrantyCases")).isEqualTo(1);
        assertThat(overview().at("/tiles/warrantyCases/current").asInt()).isEqualTo(3);
        assertThat(drill("overview", "warranty", null)).isEqualTo(3);
    }

    /**
     * A Remake of the left eye leaves two active JOBs on the order line: the first for the right eye, the new one for the
     * left. Each lens is listed once, with its own JOB, and the rows match the tile (lenses, eyes, requests) or, where the
     * tile counts orders, name exactly that many orders.
     */
    @Test
    void oneEyeRemakeListsEachLensOnce() {
        var pair = data.pair("RX-1", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-11-01");
        for (long eye : new long[] {pair.right(), pair.left()}) data.eye(eye, "over_limit=1, prism=0.5, prism_base_in=0.5");
        data.item(pair, "tint_type='SOLID', tint_color='Gray', tint_density=50");
        long first = data.job(pair, null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        data.decide(data.defect(first, "L", 1, null, 2, "2026-11-03"), "REMAKE", "L", "2026-11-03");
        long remake = data.job(pair, first, "L", ReportTestData.BLANK_SV, "2026-11-04");
        jdbc.update("UPDATE production_job SET job_active=1 WHERE id=?", first);
        data.qc(first, 'R', "QC2", "PASS", "2026-11-05");
        data.qc(remake, 'L', "QC2", "PASS", "2026-11-05");
        data.delivered(pair, "2026-11-06");
        data.warranty(pair, "BOTH", 7, null, null, "2026-11-10");

        for (JsonNode rows : List.of(sourceRows("overview", "revenue", null), sourceRows("rx-technical", "index", "1.56"),
                sourceRows("rx-technical", "overSpec", null), sourceRows("rx-technical", "prism", null),
                sourceRows("rx-technical", "tint", null), sourceRows("overview", "lenses", null))) {
            assertThat(texts(rows, "eye")).containsExactlyInAnyOrder("R", "L");
            assertThat(texts(rows, "orderCode")).containsOnly("RX-1");
            for (JsonNode row : rows) {
                assertThat(row.get("jobNo").asText()).isEqualTo("J" + ("R".equals(row.get("eye").asText()) ? first : remake));
            }
        }
        JsonNode tiles = overview().get("tiles");
        assertThat(drill("overview", "lenses", null)).isEqualTo(tiles.at("/lensesProduced/current").asInt()).isEqualTo(2);
        assertThat(drill("overview", "defects", null)).isEqualTo(tiles.at("/defectiveLenses/current").asInt()).isEqualTo(1);
        assertThat(drill("overview", "warranty", null)).isEqualTo(tiles.at("/warrantyCases/current").asInt()).isEqualTo(1);
        // Three blanks were really used: the scrapped left lens is a lens of its own.
        assertThat(drill("blanks", "blanks", null))
                .isEqualTo(data("/dashboard/blanks?" + NOVEMBER).at("/tiles/blanksUsed/current").asInt()).isEqualTo(3);
        JsonNode rx = data("/dashboard/rx-technical?" + NOVEMBER);
        assertThat(rx.at("/eyes/current").asInt()).isEqualTo(2);
        for (String tile : new String[] {"/overSpec/orders", "/prism/orders", "/tint/orders"}) {
            assertThat(rx.at(tile + "/current").asInt()).as(tile).isEqualTo(1);
        }
    }

    /**
     * GBR-DR-03: the frozen order total is shared over the lines by line amount, the remainder on the last line.
     * RX-1, discount: SV 1,000,000 + BF 500,000, total 1,000,001: SV floor(666,667.33) = 666,667, BF 333,334.
     * RX-2, service 300,000: FF PRO 1,000,000, total 1,300,000: all of it on the only line.
     * RX-3, three equal lines (SV, Smart Thin, FF PRO), total 100,000: 33,333 + 33,333 + 33,334.
     */
    @Test
    void revenueOfTheGroupsAddsUpToTheTile() {
        var discounted = data.pair("RX-1", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-11-01");
        data.line(discounted, 2, ReportTestData.BF, 500_000);
        data.total(discounted, 1_500_000, 1_000_001);
        var withService = data.pair("RX-2", ReportTestData.FF_PRO, "SUCCESS_DELIVERY", "2026-11-01");
        data.service(withService, ReportTestData.TINT, 300_000);
        data.total(withService, 1_300_000, 1_300_000);
        var three = data.pair("RX-3", ReportTestData.SV, "SUCCESS_DELIVERY", "2026-11-01");
        data.line(three, 2, ReportTestData.SMART_THIN, 1_000_000);
        data.line(three, 3, ReportTestData.FF_PRO, 1_000_000);
        data.total(three, 3_000_000, 100_000);
        for (var pair : List.of(discounted, withService, three)) data.delivered(pair, "2026-11-10");

        long tile = 1_000_001 + 1_300_000 + 100_000;
        JsonNode overview = overview();
        assertThat(overview.at("/tiles/revenue/current").asLong()).isEqualTo(tile);

        // Lens types: SV 666,667 + 33,333 + 33,333 (Smart Thin is SV), BF 333,334, FF PRO 1,300,000 + 33,334.
        assertThat(revenueOf("SV")).isEqualTo(733_333);
        assertThat(revenueOf("BF")).isEqualTo(333_334);
        assertThat(revenueOf("FF_PRO")).isEqualTo(1_333_334);
        assertThat(revenueOf("SV") + revenueOf("BF") + revenueOf("FF_PRO")).isEqualTo(tile);

        JsonNode designs = overview.get("revenueByDesign");
        assertThat(valueOf(designs, "design", "Smart Thin", "revenue")).isEqualTo(33_333);
        assertThat(valueOf(designs, "design", "Standard", "revenue")).isEqualTo(tile - 33_333);
        for (String attribute : new String[] {"LENS_TYPE", "DESIGN", "INDEX", "MATERIAL", "COLOR", "FEATURE", "COATING"}) {
            long sum = 0;
            for (JsonNode row : data("/dashboard/products?" + NOVEMBER + "&attribute=" + attribute).get("rows")) {
                sum += row.get("revenue").asLong();
            }
            assertThat(sum).as(attribute).isEqualTo(tile);
        }
    }

    private long revenueOf(String lensGroup) {
        return data("/dashboard/overview?" + NOVEMBER + "&lensGroup=" + lensGroup).at("/tiles/revenue/current").asLong();
    }

    /** An SV pair in production in November whose two lenses pass QC2 on 04/11. */
    private long producedPair(String code) {
        return producedPair(code, ReportTestData.SV);
    }

    private long producedPair(String code, long product) {
        long job = data.job(data.pair(code, product, "IN_PROCESS", "2026-11-01"), null, "RL", ReportTestData.BLANK_SV, "2026-11-02");
        data.produced(job, "2026-11-04");
        return job;
    }

    private JsonNode overview() {
        return data("/dashboard/overview?" + NOVEMBER);
    }

    private JsonNode sources(String metric) {
        return data("/reports/production-statistics/sources?" + PERIOD + "&metric=" + metric);
    }

    private int drill(String screen, String metric, String key) {
        return drill(screen, metric, key, "");
    }

    private int drill(String screen, String metric, String key, String options) {
        return data(sourcePath(screen, metric, key) + options).get("totalElements").asInt();
    }

    private JsonNode sourceRows(String screen, String metric, String key) {
        return data(sourcePath(screen, metric, key)).get("content");
    }

    private static String sourcePath(String screen, String metric, String key) {
        return "/dashboard/sources?screen=" + screen + "&metric=" + metric + "&" + PERIOD
                + (key == null ? "" : "&key=" + key.replace("|", "%7C"));
    }
}
