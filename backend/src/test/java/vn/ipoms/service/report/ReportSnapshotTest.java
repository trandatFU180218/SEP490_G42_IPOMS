package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

/**
 * Guards the report module against unintended changes: every answer (JSON and Excel cells) for a fixed data set must equal
 * the stored one. A difference means the behaviour changed. Only after a decided change of a figure, write the file again
 * with {@code -DargLine=-Dreport.snapshot.write=true} and review its diff.
 */
class ReportSnapshotTest extends ReportMySqlTest {

    private static final Path STORED = Path.of("src", "test", "resources", "report", "report-snapshot.json");

    @Test
    void everyAnswerEqualsTheStoredOne() throws java.io.IOException {
        insertTwoMonths();
        JsonNode actual = ReportSnapshot.take(this::call, json, "2026-11-01", "2026-11-30", "2026-10-01", "2026-10-31");
        if (Boolean.getBoolean("report.snapshot.write")) {
            Files.createDirectories(STORED.getParent());
            StringBuilder lines = new StringBuilder("{\n");
            actual.fields().forEachRemaining(entry -> lines.append(lines.length() > 2 ? ",\n" : "")
                    .append(json.getNodeFactory().textNode(entry.getKey())).append(": ").append(entry.getValue()));
            Files.writeString(STORED, lines.append("\n}\n"));
        }
        JsonNode stored = json.readTree(STORED.toFile());
        // Compared through text: numbers read from a file and numbers built in memory have different node types.
        List<String> changed = new ArrayList<>();
        stored.fieldNames().forEachRemaining(path -> {
            String now = String.valueOf(actual.get(path)), before = stored.get(path).toString();
            if (!now.equals(before)) changed.add(path + "\n  stored: " + before + "\n  actual: " + now);
        });
        actual.fieldNames().forEachRemaining(path -> {
            if (!stored.has(path)) changed.add(path + "\n  not stored");
        });
        assertThat(changed).isEmpty();
        assertThat(stored.size()).isGreaterThan(300);
    }

    /** October and November: every product, order status, defect decision, warranty result, prism, tint and stage case. */
    private void insertTwoMonths() {
        for (int month = 10; month <= 11; month++) {
            String day = "2026-" + month + "-";
            List<Long> jobs = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                long product = new long[] {ReportTestData.SV, ReportTestData.SV, ReportTestData.SMART_THIN, ReportTestData.BF,
                        ReportTestData.SV, ReportTestData.PHOTOCHROMIC}[i % 6];
                String date = day + String.format("%02d", 3 + i);
                var pair = data.pair("RX-" + month + String.format("%02d", i), product, i < 8 ? "SUCCESS_DELIVERY" : "IN_PROCESS", date);
                data.eye(pair.right(), "sph=" + List.of("-1", "-3.25", "-7", "-11", "1.5", "4").get(i % 6) + ", cyl="
                        + List.of("0", "-2.25", "-3.5", "-4.25").get(i % 4));
                if (i % 4 == 1) data.eye(pair.right(), "prism=0.5, prism_base_in=0.5");
                if (i % 4 == 1) data.eye(pair.left(), "prism=" + (i + 1) + ", prism_base_up=" + (i + 1));
                if (i % 5 == 0) data.item(pair, "tint_type='" + (i == 0 ? "SOLID" : "GRADIENT") + "', tint_color='Gray', tint_density=" + (i == 0 ? 50 : 75));
                if (i % 5 == 0) data.service(pair, ReportTestData.TINT, 300000);
                if (i % 6 == 3) data.eye(pair.left(), "over_limit=1");
                if (i == 3) data.service(pair, ReportTestData.OVER_SPEC, 275000);
                if (i == 1) data.service(pair, ReportTestData.MIRROR, 1500000);
                if (i == 1) data.item(pair, "mirror_color='Blue'");
                if (i % 6 == 5) data.service(pair, ReportTestData.BLUE_RELAX, 500000);

                long job = data.job(pair, null, "RL", product == ReportTestData.BF ? ReportTestData.BLANK_FT : ReportTestData.BLANK_SV, date);
                jobs.add(job);
                data.run(job, 1, ReportTestData.WORKER_1, "BOTH", "FINISHED", false, 0, i % 7 == 0, 10 + i, date + "T09:00");
                data.run(job, 2, i % 2 == 0 ? ReportTestData.WORKER_1 : ReportTestData.WORKER_2, "BOTH", i == 9 ? "STOPPED" : "FINISHED",
                        false, i == 9 ? 1 : 0, false, 35, date + "T11:00");
                for (char side : new char[] {'R', 'L'}) data.qc(job, side, "QC1", i == 6 && side == 'R' ? "FAIL" : "PASS", date + "T12:00");
                if (i != 7) data.produced(job, date + "T18:00");
                if (i < 8) data.delivered(pair, day + (18 + i));
                if (i == 6) {
                    data.decide(data.defect(job, "R", 2, ReportTestData.WORKER_1, 2, date + "T12:05"), "REWORK", "R", date + "T13:00");
                    data.run(job, 2, ReportTestData.WORKER_1, "R", "FINISHED", true, 0, false, 25, date + "T15:00");
                }
                if (i == 7) {
                    data.decide(data.defect(job, "BOTH", 3, ReportTestData.WORKER_2, 2, date + "T12:05"), "REMAKE", "BOTH", date + "T13:00");
                    long remake = data.job(pair, job, "RL", ReportTestData.BLANK_SV, date + "T14:00");
                    data.run(remake, 1, ReportTestData.WORKER_2, "BOTH", "FINISHED", false, 0, false, 15, date + "T16:00");
                    data.produced(remake, date + "T19:00");
                }
                if (i == 1) data.warranty(pair, "L", 7, "FREE", "FACTORY", day + "25");
                if (i == 2) data.warranty(pair, "BOTH", 6, "CHARGEABLE", "CUSTOMER_USE", day + "26");
                if (i == 4) data.warranty(pair, "R", 1, null, null, day + "27");
            }
            data.batch("HC-26" + month + "20-01", 3, ReportTestData.WORKER_2, 300, day + "20T16:00", jobs.get(0), jobs.get(1), jobs.get(2));
            data.pair("RX-RET" + month, ReportTestData.SV, "RETURNED", day + "05");
            data.pair("RX-CAN" + month, ReportTestData.SV, "CANCELLED", day + "05");
        }
        // Enough defects in one design x index group for the alert table.
        long pair = data.job(data.pair("RX-ALERT", ReportTestData.SV, "IN_PROCESS", "2026-11-20"), null, "RL", ReportTestData.BLANK_SV, "2026-11-20");
        data.produced(pair, "2026-11-21");
        data.decide(data.defect(pair, "BOTH", 5, ReportTestData.WORKER_2, 4, "2026-11-22"), "REWORK", "BOTH", "2026-11-22");
        // FF PRO: enough lenses to show a defect rate.
        for (int i = 0; i < 5; i++) {
            var progressive = data.pair("RX-FF" + i, ReportTestData.FF_PRO, "SUCCESS_DELIVERY", "2026-11-23");
            long job = data.job(progressive, null, "RL", ReportTestData.BLANK_FT, "2026-11-23");
            data.produced(job, "2026-11-24");
            data.delivered(progressive, "2026-11-25");
            if (i == 0) data.decide(data.defect(job, "R", 1, ReportTestData.WORKER_1, 2, "2026-11-24"), "REWORK", "R", "2026-11-24");
        }
    }
}
