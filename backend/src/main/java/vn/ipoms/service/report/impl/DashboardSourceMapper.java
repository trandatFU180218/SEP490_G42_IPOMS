package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.repository.report.ReportRows.SourceLens;

/** Source rows as shown in the drill-down window and in the Details sheet. */
final class DashboardSourceMapper {

    private DashboardSourceMapper() {
    }

    static DashboardResponses.SourceRow sourceRow(SourceLens row, boolean showAmount) {
        return new DashboardResponses.SourceRow(row.id(), row.sourceDate(), row.orderCode(), row.jobNo(),
                row.dealerCode(), row.product(), row.side(), row.sph(), row.cyl(), row.axis(), row.addPower(),
                formatPrism(row), services(row), row.blankCode(), row.index(), row.base(), row.dia(), row.brand(),
                row.defectGroup(), row.detectionStage(), row.disposition(), showAmount ? row.totalAmount() : null);
    }

    private static List<String> services(SourceLens row) {
        List<String> values = new ArrayList<>();
        if (row.services() != null && !row.services().isBlank()) {
            values.addAll(List.of(row.services().split("\u001F")));
        }

        if (row.tintType() != null) {
            values.add("Tint " + row.tintType() + (row.tintDensity() == null ? "" : " " + row.tintDensity() + "%"));
        }

        if (row.mirrorColor() != null) {
            values.add("Mirror " + row.mirrorColor());
        }

        return values;
    }

    private static String formatPrism(SourceLens row) {
        List<String> parts = new ArrayList<>();
        addPrism(parts, "B.I", row.prismBaseIn());
        addPrism(parts, "B.O", row.prismBaseOut());
        addPrism(parts, "B.U", row.prismBaseUp());
        addPrism(parts, "B.D", row.prismBaseDown());

        if (!parts.isEmpty()) {
            return String.join(" · ", parts);
        }

        return row.prism() == null || row.prism().signum() == 0 ? null : row.prism().toPlainString();
    }

    private static void addPrism(List<String> parts, String label, BigDecimal value) {
        if (DashboardRules.isPositive(value)) {
            parts.add(label + " " + value.toPlainString());
        }
    }
}
