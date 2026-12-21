package vn.ipoms.repository.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Rows read by the report queries. Component names are the column names of the query in camelCase. */
public final class ReportRows {

    private ReportRows() {
    }

    // ---- Overview

    public record NamedCount(String key, String name, long count) { }

    public record MonthDefects(String month, long lenses, long defects) { }

    public record MonthOutput(String month, String lensGroup, long count) { }

    public record DesignRevenue(String design, BigDecimal revenue) { }

    public record DesignIndexDefects(String design, String index, long lenses, long defects) { }

    // ---- Products

    /** One value of the chosen attribute: sales of the orders delivered, lenses produced and defective in the period. */
    public record ProductFigures(String value, BigDecimal sold, long pairs, BigDecimal revenue, long lenses, long defects,
                                 long warrantyCases) { }

    public record HeatFigures(String x, String y, long lenses, long defects) { }

    // ---- Blanks

    /** Blanks of one kind; base, dia and addPower are null when the blank list has no value. */
    public record BlankUsage(String index, String base, Integer dia, String addPower, String brand, String family,
                             long used, long remake) { }

    // ---- RX technical

    /** One eye of a submitted order with the facts counted on the screen. */
    public record RxEye(long orderId, String index, BigDecimal sph, BigDecimal cyl, BigDecimal prism, BigDecimal prismBaseIn,
                        BigDecimal prismBaseOut, BigDecimal prismBaseUp, BigDecimal prismBaseDown, boolean overLimit,
                        String tintType, Integer tintDensity, boolean smartThin, boolean smartThinOver, boolean overSpecCharged,
                        boolean mirrorCoating, boolean blueRelaxPhotochromic, boolean polarised) { }

    // ---- Source rows behind a dashboard figure

    public record SourceLens(Long id, LocalDate sourceDate, String orderCode, String dealerCode, String product, String side,
                             BigDecimal sph, BigDecimal cyl, Integer axis, BigDecimal addPower, BigDecimal prism,
                             BigDecimal prismBaseIn, BigDecimal prismBaseOut, BigDecimal prismBaseUp, BigDecimal prismBaseDown,
                             BigDecimal totalAmount, String jobNo, String blankCode, String index, BigDecimal base, Integer dia,
                             String brand, String defectGroup, String detectionStage, String disposition, String tintType,
                             Integer tintDensity, String mirrorColor, String services) { }

    // ---- Production

    /**
     * One stage record. {@code quantity} = lenses of its JOB within its eye scope; {@code standardMinutes} = the standard
     * stored with the run, 0 when none was stored, null for an inspection.
     */
    public record StageRun(long id, Long workerId, String employeeCode, String fullName, Long stageId, Integer stageNo,
                           String stageName, boolean batchStage, String status, boolean rework, LocalDateTime startedAt,
                           LocalDateTime completedAt, int ngQty, boolean flagged, String jobNo, String attemptType,
                           String orderCode, String batchCode, String qcResult, int quantity, Integer standardMinutes) { }

    /** Defect reports naming a worker as responsible, per worker and responsible stage. */
    public record AttributedDefects(long workerId, String employeeCode, String fullName, long stageId, Integer stageNo,
                                    String stageName, boolean batchStage, long count) { }

    public record QcCount(long employeeId, String employeeCode, String fullName, String checkpoint, String result, long count) { }

    public record FirstPass(long inspected, long passedFirst) { }
}
