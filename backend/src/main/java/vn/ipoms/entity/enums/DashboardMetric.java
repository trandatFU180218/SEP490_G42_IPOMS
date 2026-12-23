package vn.ipoms.entity.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import lombok.Getter;

/**
 * Every figure of the management dashboards that can be drilled down or exported (UC-DR-01 to UC-DR-05). To add a
 * figure, add it here: the source query and the export switch over all values, so the compiler lists what is still
 * missing.
 */
@Getter
public enum DashboardMetric {
    LENSES(Screen.OVERVIEW, "lenses", Basis.QC2_PASSED, Trait.TILE),
    REVENUE(Screen.OVERVIEW, "revenue", Basis.DELIVERED, Trait.TILE, Trait.COMMERCIAL),
    PAIRS(Screen.OVERVIEW, "pairs", Basis.DELIVERED),
    WARRANTY(Screen.OVERVIEW, "warranty", Basis.WARRANTY_REQUESTED, Trait.TILE),
    WARRANTY_RESULT(Screen.OVERVIEW, "warrantyResult", Basis.WARRANTY_REQUESTED),
    DEFECTS(Screen.OVERVIEW, "defects", Basis.DEFECTIVE_LENS, Trait.TILE),
    MONTH(Screen.OVERVIEW, "month", Basis.QC2_PASSED),
    DEFECT_MONTH(Screen.OVERVIEW, "defectMonth", Basis.DEFECTIVE_LENS, Trait.RATE),
    DEFECT_GROUP(Screen.OVERVIEW, "defectGroup", Basis.DEFECTIVE_LENS),
    DESIGN(Screen.OVERVIEW, "design", Basis.DELIVERED, Trait.COMMERCIAL),
    ALERT(Screen.OVERVIEW, "alert", Basis.DEFECTIVE_LENS),

    PRODUCT_ROW(Screen.PRODUCTS, "row", Basis.DEFECTIVE_LENS),
    HEAT_CELL(Screen.PRODUCTS, "cell", Basis.DEFECTIVE_LENS, Trait.RATE),

    BLANKS(Screen.BLANKS, "blanks", Basis.JOB_APPROVED, Trait.TILE),
    REMAKE(Screen.BLANKS, "remake", Basis.JOB_APPROVED, Trait.TILE),
    INDEX_BASE(Screen.BLANKS, "indexBase", Basis.JOB_APPROVED),
    DIA(Screen.BLANKS, "dia", Basis.JOB_APPROVED),
    ADD(Screen.BLANKS, "add", Basis.JOB_APPROVED),
    BRAND(Screen.BLANKS, "brand", Basis.JOB_APPROVED),
    FAMILY(Screen.BLANKS, "family", Basis.JOB_APPROVED),

    ORDERS(Screen.RX_TECHNICAL, "orders", Basis.SUBMITTED),
    EYES(Screen.RX_TECHNICAL, "eyes", Basis.SUBMITTED),
    INDEX(Screen.RX_TECHNICAL, "index", Basis.SUBMITTED),
    POWER(Screen.RX_TECHNICAL, "power", Basis.SUBMITTED),
    CYL(Screen.RX_TECHNICAL, "cyl", Basis.SUBMITTED),
    OVER_SPEC(Screen.RX_TECHNICAL, "overSpec", Basis.SUBMITTED, Trait.TILE),
    SMART_THIN(Screen.RX_TECHNICAL, "smartThin", Basis.SUBMITTED, Trait.TILE),
    SMART_THIN_OVER(Screen.RX_TECHNICAL, "smartThinOver", Basis.SUBMITTED, Trait.TILE),
    PRISM(Screen.RX_TECHNICAL, "prism", Basis.SUBMITTED, Trait.TILE),
    PRISM_POWER(Screen.RX_TECHNICAL, "prismPower", Basis.SUBMITTED),
    PRISM_BASE(Screen.RX_TECHNICAL, "prismBase", Basis.SUBMITTED),
    TINT(Screen.RX_TECHNICAL, "tint", Basis.SUBMITTED, Trait.TILE),
    TINT_TYPE(Screen.RX_TECHNICAL, "tintType", Basis.SUBMITTED),
    TINT_DENSITY(Screen.RX_TECHNICAL, "tintDensity", Basis.SUBMITTED),
    MIRROR(Screen.RX_TECHNICAL, "MIRROR", Basis.SUBMITTED, Trait.TILE),
    BLUE_RELAX_PHOTOCHROMIC(Screen.RX_TECHNICAL, "BLUE_RELAX_PHOTOCHROMIC", Basis.SUBMITTED, Trait.TILE),
    POLARIZED(Screen.RX_TECHNICAL, "POLARIZED", Basis.SUBMITTED, Trait.TILE);

    /** A dashboard tab, its name in the API and the permission that opens it. */
    @Getter
    public enum Screen {
        OVERVIEW("overview", "DASHBOARD_OVERVIEW_VIEW"),
        PRODUCTS("products", "DASHBOARD_OVERVIEW_VIEW"),
        BLANKS("blanks", "DASHBOARD_BLANK_VIEW"),
        RX_TECHNICAL("rx-technical", "DASHBOARD_RX_VIEW");

        private final String code;
        private final String permission;

        Screen(String code, String permission) {
            this.code = code;
            this.permission = permission;
        }

        public static Optional<Screen> of(String code) {
            String wanted = code.toLowerCase(Locale.ROOT);
            return Arrays.stream(values()).filter(screen -> screen.code.equals(wanted)).findFirst();
        }
    }

    /** The event that puts a source row into the period. */
    public enum Basis { QC2_PASSED, DELIVERED, WARRANTY_REQUESTED, DEFECTIVE_LENS, JOB_APPROVED, SUBMITTED }

    private enum Trait {
        /** A single number: it can be drilled down without a key. */
        TILE,
        /** A percentage: 0 is a value, not missing data. */
        RATE,
        /** Shows money: hidden from the Lab Leader (GBR-LL-24). */
        COMMERCIAL
    }

    private final Screen screen;
    /** Name in the API. */
    private final String code;
    private final Basis basis;
    private final boolean tile;
    private final boolean rate;
    private final boolean commercial;

    DashboardMetric(Screen screen, String code, Basis basis, Trait... traits) {
        this.screen = screen;
        this.code = code;
        this.basis = basis;
        List<Trait> given = List.of(traits);
        this.tile = given.contains(Trait.TILE);
        this.rate = given.contains(Trait.RATE);
        this.commercial = given.contains(Trait.COMMERCIAL);
    }

    public static Optional<DashboardMetric> of(Screen screen, String code) {
        return Arrays.stream(values()).filter(metric -> metric.screen == screen && metric.code.equals(code))
                .findFirst();
    }
}
