package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.dto.response.report.DashboardResponses.NamedCount;
import vn.ipoms.repository.report.ReportRows.BlankUsage;
import vn.ipoms.repository.report.ReportRows.DesignIndexDefects;
import vn.ipoms.repository.report.ReportRows.RxEye;

/** How rows are grouped, named and counted: one definition for the dashboard screens and their Excel files. */
final class DashboardRules {

    private static final Set<String> ATTRIBUTES =
            Set.of("LENS_TYPE", "DESIGN", "INDEX", "MATERIAL", "COLOR", "FEATURE", "COATING");

    private DashboardRules() {
    }

    /** GBR-DR-04: enough lenses and a defect rate at or above the alert threshold. */
    static boolean reachesAlert(DesignIndexDefects row, DashboardResponses.Thresholds thresholds) {
        return row.lenses() > 0 && row.lenses() >= thresholds.alertMinLenses()
                && BigDecimal.valueOf(row.defects()).multiply(BigDecimal.valueOf(100))
                        .compareTo(thresholds.alertPercent().multiply(BigDecimal.valueOf(row.lenses()))) >= 0;
    }

    static String diaLabel(BlankUsage row) {
        return row.dia() == null ? "N/A" : row.dia().toString();
    }

    /** A blank without ADD is an SV blank; the source list uses the same name. */
    static String addLabel(BlankUsage row) {
        return row.addPower() == null ? "SV" : row.addPower();
    }

    static String powerRange(BigDecimal sph) {
        if (sph.compareTo(BigDecimal.valueOf(3)) > 0) {
            return "HYPEROPIA_HIGH";
        }

        if (sph.signum() > 0) {
            return "HYPEROPIA";
        }

        if (sph.compareTo(BigDecimal.valueOf(-2)) >= 0) {
            return "MYOPIA_LIGHT";
        }

        if (sph.compareTo(BigDecimal.valueOf(-6)) >= 0) {
            return "MYOPIA_MODERATE";
        }

        if (sph.compareTo(BigDecimal.valueOf(-10)) >= 0) {
            return "MYOPIA_HIGH";
        }

        return "MYOPIA_VERY_HIGH";
    }

    static boolean beyondCyl(RxEye eye, int limit) {
        return eye.cyl().abs().compareTo(BigDecimal.valueOf(limit)) > 0;
    }

    static long orderCount(List<RxEye> eyes, Predicate<RxEye> condition) {
        return eyes.stream().filter(condition).map(RxEye::orderId).distinct().count();
    }

    /** Orders per value: both eyes of an order with the same value count once; eyes without a value are left out. */
    static List<NamedCount> ordersBy(List<RxEye> eyes, Function<RxEye, String> value) {
        Map<String, Set<Long>> orders = new LinkedHashMap<>();
        for (RxEye eye : eyes) {
            String key = value.apply(eye);
            if (key != null) {
                orders.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(eye.orderId());
            }
        }

        return orders.entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey(), entry.getKey(), entry.getValue().size())).toList();
    }

    static boolean hasPrism(RxEye eye) {
        return isPositive(eye.prism());
    }

    static boolean hasTint(RxEye eye) {
        return eye.tintType() != null;
    }

    static String tintDensityLabel(RxEye eye) {
        return eye.tintDensity() == null ? null : eye.tintDensity().toString();
    }

    static String prismRange(RxEye eye) {
        if (!hasPrism(eye)) {
            return null;
        }

        if (eye.prism().compareTo(BigDecimal.ONE) <= 0) {
            return "0-1";
        }

        return eye.prism().compareTo(BigDecimal.valueOf(3)) <= 0 ? "1-3" : ">3";
    }

    /** An order with two base directions counts in both. */
    static List<NamedCount> prismBases(List<RxEye> eyes) {
        return List.of(
                new NamedCount("BI", "BI", orderCount(eyes, eye -> isPositive(eye.prismBaseIn()))),
                new NamedCount("BO", "BO", orderCount(eyes, eye -> isPositive(eye.prismBaseOut()))),
                new NamedCount("BU", "BU", orderCount(eyes, eye -> isPositive(eye.prismBaseUp()))),
                new NamedCount("BD", "BD", orderCount(eyes, eye -> isPositive(eye.prismBaseDown()))));
    }

    static boolean isPositive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    static String normalizedAttribute(String attribute) {
        String value = attribute == null ? "LENS_TYPE" : attribute.toUpperCase(Locale.ROOT);
        return ATTRIBUTES.contains(value) ? value : "LENS_TYPE";
    }

    /** Sum of a count per label, in the order of the rows. */
    static <T> Map<String, BigDecimal> series(List<T> rows, Function<T, String> label, Function<T, Long> count) {
        return sums(rows, label, row -> BigDecimal.valueOf(count.apply(row)));
    }

    static <T> Map<String, BigDecimal> sums(List<T> rows, Function<T, String> label, Function<T, BigDecimal> measure) {
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        for (T row : rows) {
            sums.merge(label.apply(row), measure.apply(row), BigDecimal::add);
        }

        return sums;
    }

    static long total(List<BlankUsage> rows, Function<BlankUsage, Long> measure) {
        return rows.stream().mapToLong(measure::apply).sum();
    }
}
