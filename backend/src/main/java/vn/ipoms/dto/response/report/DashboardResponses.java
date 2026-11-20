package vn.ipoms.dto.response.report;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class DashboardResponses {
    private DashboardResponses() { }

    public record Period(LocalDate from, LocalDate to) { }
    public record Compared(BigDecimal current, BigDecimal previous) { }
    public record Thresholds(BigDecimal defectTargetPercent, BigDecimal alertPercent,
                             int alertMinLenses, int minSample) { }
    public record NamedCount(String key, String name, long count) { }
    public record Meta(Period period, Period comparison, boolean comparisonHasData, Thresholds thresholds) { }

    public record Overview(@JsonUnwrapped Meta meta, Tiles tiles, List<NamedCount> warrantyByResult,
                           List<MonthDefect> defectTrend, List<Map<String, Object>> outputByGroup,
                           List<NamedCount> defectGroups, List<DesignRevenue> revenueByDesign,
                           List<Alert> alerts) { }
    public record Tiles(Compared lensesProduced, Compared revenue, Compared pairsDelivered,
                        Compared warrantyCases, Compared defectiveLenses) { }
    public record MonthDefect(String month, long lenses, long defects) { }
    public record DesignRevenue(String design, BigDecimal revenue) { }
    public record Alert(String design, String index, long lenses, long defects) { }

    public record Products(@JsonUnwrapped Meta meta, String attribute, List<ProductRow> rows, Heat heat) { }
    public record ProductRow(String value, Compared lensesSold, BigDecimal revenue, long pairs,
                             long lenses, long defects, long warrantyCases) { }
    public record Heat(String x, String y, List<String> xValues, List<String> yValues, List<HeatCell> cells) { }
    public record HeatCell(String x, String y, long lenses, long defects) { }

    public record Blanks(@JsonUnwrapped Meta meta, LocalDate firstBlankDate, BlankTiles tiles,
                         List<IndexBase> indexBase, List<NamedCount> byDia,
                         List<NamedCount> byAdd, List<NamedCount> byBrand,
                         List<BlankLoss> lossByFamily) { }
    public record BlankTiles(Compared blanksUsed, Compared remakeBlanks) { }
    public record IndexBase(String index, String base, long count) { }
    public record BlankLoss(String family, long used, long remake) { }

    public record RxTechnical(@JsonUnwrapped Meta meta, Compared orders, Compared eyes,
                              List<PowerByIndex> powerByIndex, List<HighCyl> highCyl,
                              ComparedPair overSpec, SmartThin smartThin,
                              Prism prism, Tint tint, List<SpecialCoating> specialCoatings) { }
    public record ComparedPair(Compared orders, Compared surchargeOrders) { }
    public record SmartThin(Compared orders, Compared overLimit) { }
    public record PowerByIndex(String index, long eyes, Map<String, Long> ranges) { }
    public record HighCyl(String index, long eyes, long beyond2, long beyond3, long beyond4) { }
    public record Prism(Compared orders, List<NamedCount> byPower, List<NamedCount> byBase) { }
    public record Tint(Compared orders, List<NamedCount> byType, List<NamedCount> byDensity) { }
    public record SpecialCoating(String key, String name, Compared orders) { }

    public record SourceRow(Long id, LocalDate date, String orderCode, String jobNo,
                            String dealerCode, String product, String eye, BigDecimal sph,
                            BigDecimal cyl, Integer axis, BigDecimal add, String prism,
                            List<String> services, String blankCode, String index,
                            BigDecimal base, Integer dia, String brand, String defectGroup,
                            String detectionStage, String disposition, BigDecimal amount) { }
}
