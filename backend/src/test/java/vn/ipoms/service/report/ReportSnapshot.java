package vn.ipoms.service.report;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Everything the report module answers for one data set: the JSON of every endpoint and the cells of every Excel file, with
 * each figure drilled down and exported. The keys to drill into come from the screens themselves.
 */
final class ReportSnapshot {

    private static final String PERIOD = "from=%s&to=%s";
    private static final List<String> ATTRIBUTES = List.of("LENS_TYPE", "DESIGN", "INDEX", "MATERIAL", "COLOR", "FEATURE", "COATING");

    private final Function<String, MockHttpServletResponse> api;
    private final ObjectMapper json;
    private final String period;
    private final String full;
    private final ObjectNode result;

    private ReportSnapshot(Function<String, MockHttpServletResponse> api, ObjectMapper json, String from, String to,
            String compareFrom, String compareTo) {
        this.api = api;
        this.json = json;
        this.period = PERIOD.formatted(from, to);
        this.full = period + "&compareFrom=" + compareFrom + "&compareTo=" + compareTo;
        this.result = json.createObjectNode();
    }

    static ObjectNode take(Function<String, MockHttpServletResponse> api, ObjectMapper json, String from, String to,
            String compareFrom, String compareTo) {
        var snapshot = new ReportSnapshot(api, json, from, to, compareFrom, compareTo);
        for (String group : List.of("", "&lensGroup=SV")) {
            snapshot.overview(group);
            snapshot.products(group);
            snapshot.blanks(group);
            snapshot.rxTechnical(group);
        }
        snapshot.production();
        snapshot.record("/reports/worker-statistics?" + snapshot.period);
        return snapshot.result;
    }

    private void overview(String group) {
        JsonNode data = record("/dashboard/overview?" + full + group);
        for (String metric : List.of("lenses", "revenue", "pairs", "warranty", "defects")) figure("overview", metric, null, group);
        figures("overview", "warrantyResult", keys(data.at("/warrantyByResult"), "key"), group);
        figures("overview", "defectMonth", keys(data.at("/defectTrend"), "month"), group);
        figures("overview", "defectGroup", keys(data.at("/defectGroups"), "key"), group);
        figures("overview", "design", keys(data.at("/revenueByDesign"), "design"), group);
        figures("overview", "alert", keys(data.at("/alerts"), "design", "index"), group);
        Set<String> months = new LinkedHashSet<>();
        for (String month : keys(data.at("/outputByGroup"), "month")) months.addAll(List.of(month + "|SV", month + "|BF"));
        figures("overview", "month", months, group);
    }

    private void products(String group) {
        for (int i = 0; i < ATTRIBUTES.size(); i++) {
            String options = group + "&attribute=" + ATTRIBUTES.get(i) + "&heatX=" + ATTRIBUTES.get(i) + "&heatY="
                    + ATTRIBUTES.get((i + 1) % ATTRIBUTES.size());
            JsonNode data = record("/dashboard/products?" + full + options);
            figures("products", "row", keys(data.at("/rows"), "value"), options);
            figures("products", "cell", keys(data.at("/heat/cells"), "x", "y"), options);
        }
    }

    private void blanks(String group) {
        JsonNode data = record("/dashboard/blanks?" + full + group);
        figure("blanks", "blanks", null, group);
        figure("blanks", "remake", null, group);
        figures("blanks", "indexBase", keys(data.at("/indexBase"), "index", "base"), group);
        figures("blanks", "dia", keys(data.at("/byDia"), "key"), group);
        figures("blanks", "add", keys(data.at("/byAdd"), "key"), group);
        figures("blanks", "brand", keys(data.at("/byBrand"), "key"), group);
        figures("blanks", "family", keys(data.at("/lossByFamily"), "family"), group);
    }

    private void rxTechnical(String group) {
        JsonNode data = record("/dashboard/rx-technical?" + full + group);
        for (String metric : List.of("orders", "eyes")) export("rx-technical", metric, null, group);
        for (String metric : List.of("overSpec", "smartThin", "smartThinOver", "prism", "tint")) figure("rx-technical", metric, null, group);
        Set<String> indexes = keys(data.at("/powerByIndex"), "index");
        figures("rx-technical", "index", indexes, group);
        Set<String> powers = new LinkedHashSet<>(), cyls = new LinkedHashSet<>();
        for (String index : indexes) {
            for (String range : List.of("MYOPIA_LIGHT", "MYOPIA_MODERATE", "MYOPIA_HIGH", "MYOPIA_VERY_HIGH", "HYPEROPIA", "HYPEROPIA_HIGH")) {
                powers.add(index + "|" + range);
            }
            for (int limit = 2; limit <= 4; limit++) cyls.add(index + "|" + limit);
        }
        figures("rx-technical", "power", powers, group);
        figures("rx-technical", "cyl", cyls, group);
        figures("rx-technical", "prismPower", keys(data.at("/prism/byPower"), "key"), group);
        figures("rx-technical", "prismBase", keys(data.at("/prism/byBase"), "key"), group);
        figures("rx-technical", "tintType", keys(data.at("/tint/byType"), "key"), group);
        figures("rx-technical", "tintDensity", keys(data.at("/tint/byDensity"), "key"), group);
        for (String metric : keys(data.at("/specialCoatings"), "key")) figure("rx-technical", metric, null, group);
    }

    private void production() {
        String root = "/reports/production-statistics";
        JsonNode data = record(root + "?" + full);
        List<String> filters = new ArrayList<>(List.of("", "&stageId=2"));
        if (data.at("/employees/0").isObject()) filters.add("&employeeId=" + data.at("/employees/0/employeeId").asLong());
        for (String filter : filters) {
            if (!filter.isEmpty()) record(root + "?" + full + filter);
            record(root + "/export?" + full + filter + "&periodType=MONTH&comparisonType=PREVIOUS");
            for (String metric : List.of("output", "original", "rework", "remakes", "yield", "time", "fast", "ng", "produced")) {
                record(root + "/sources?" + period + "&metric=" + metric + filter + "&page=0&size=200");
            }
        }
        // Pages of a small size: the order of the rows shows here.
        for (int page = 0; page < 3; page++) record(root + "/sources?" + period + "&metric=output&page=" + page + "&size=3");
    }

    private void figures(String screen, String metric, Set<String> keys, String options) {
        export(screen, metric, null, options);
        for (String key : keys) figure(screen, metric, key, options);
    }

    private void figure(String screen, String metric, String key, String options) {
        String selected = "&metric=" + metric + keyParameter(key);
        record("/dashboard/sources?screen=" + screen + "&" + period + selected + options + "&page=0&size=200");
        export(screen, metric, key, options);
    }

    private void export(String screen, String metric, String key, String options) {
        record("/dashboard/" + screen + "/export?" + full + "&metric=" + metric
                + keyParameter(key) + options);
    }

    /** Stores the answer under its path and returns the {@code data} of a JSON answer. */
    private JsonNode record(String path) {
        MockHttpServletResponse response = api.apply(path);
        try {
            if (response.getContentType() != null && response.getContentType().contains("spreadsheetml")) {
                result.set(path, workbook(response.getContentAsByteArray()));
                return json.missingNode();
            }
            JsonNode body = json.readTree(response.getContentAsString(StandardCharsets.UTF_8));
            if (response.getStatus() != 200) {
                result.set(path, json.createObjectNode().put("status", response.getStatus()).put("code", body.path("code").asText()));
                return json.missingNode();
            }
            result.set(path, body.get("data"));
            return body.get("data");
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }

    private ObjectNode workbook(byte[] content) throws IOException {
        ObjectNode sheets = json.createObjectNode();
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            workbook.forEach(sheet -> {
                ArrayNode rows = sheets.putArray(sheet.getSheetName());
                sheet.forEach(row -> {
                    ArrayNode cells = rows.addArray();
                    // The only value that depends on when the test runs.
                    boolean exportedAt = row.getCell(0) != null && "Exported at".equals(row.getCell(0).toString());
                    for (Cell cell : row) cells.add(exportedAt && cell.getColumnIndex() == 1 ? "<now>" : cell.toString());
                });
            });
        }
        return sheets;
    }

    private static String keyParameter(String key) {
        // MockMvc does not read "+" as a space.
        return key == null ? "" : "&key=" + URLEncoder.encode(key, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static Set<String> keys(JsonNode rows, String... fields) {
        Map<String, Boolean> keys = new LinkedHashMap<>();
        for (JsonNode row : rows) {
            List<String> parts = new ArrayList<>();
            for (String field : fields) parts.add(row.get(field).asText());
            keys.put(String.join("|", parts), true);
        }
        return keys.keySet();
    }
}
