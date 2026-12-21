package vn.ipoms.repository.report;

import static vn.ipoms.repository.report.ReportSql.BLUE_RELAX_PHOTOCHROMIC;
import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS;
import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS_BY_MONTH;
import static vn.ipoms.repository.report.ReportSql.DELIVERED_REVENUE;
import static vn.ipoms.repository.report.ReportSql.MIRROR_COATING;
import static vn.ipoms.repository.report.ReportSql.SMART_THIN_LIMIT;
import static vn.ipoms.repository.report.ReportSql.SMART_THIN_OVER;
import static vn.ipoms.repository.report.ReportSql.SUBMITTED_ORDER;
import static vn.ipoms.repository.report.ReportSql.SUCCESSFUL_DELIVERY_DATE;
import static vn.ipoms.repository.report.ReportSql.attributeExpression;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.SourceLens;

/** Orders, lenses and JOBs behind a dashboard figure (UC-DR-01 step 6.1 and the like). */
@Repository
public class DashboardSourceRepository extends ReportQueries {

    public DashboardSourceRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    /** Whitelisted dashboard drill-down dimensions assembled by the service layer. */
    public record DashboardSourceQuery(LocalDate from, LocalDate to, String lensGroup,
                                       String screen, String metric, String key,
                                       String attribute, String heatX, String heatY,
                                       Set<String> includedAlertGroups) {
        public DashboardSourceQuery(LocalDate from, LocalDate to, String lensGroup, String screen,
                String metric, String key, String attribute, String heatX, String heatY) {
            this(from, to, lensGroup, screen, metric, key, attribute, heatX, heatY, null);
        }
    }

    public List<SourceLens> dashboardSources(DashboardSourceQuery query, int limit, long offset) {
        Map<String, Object> params = sourceParams(query);
        params.put("limit", limit);
        params.put("offset", offset);
        return rows(SourceLens.class, sourceSql(query, false) +
                " ORDER BY source_date DESC, oe.id DESC, pj.id DESC, id DESC LIMIT :limit OFFSET :offset", params);
    }

    public long dashboardSourceCount(DashboardSourceQuery query) {
        return number(sourceSql(query, true), sourceParams(query)).longValue();
    }

    /** Figures whose source rows are the defective lenses. */
    private static final Set<String> DEFECT_METRICS = Set.of("defects", "defectMonth", "defectGroup", "alert", "row", "cell");

    private String sourceSql(DashboardSourceQuery query, boolean count) {
        boolean defectMetric = DEFECT_METRICS.contains(query.metric());
        boolean warrantyMetric = Set.of("warranty", "warrantyResult").contains(query.metric());
        boolean historicalAttempts = "blanks".equals(query.screen())
                || Set.of("lenses", "month").contains(query.metric());
        String defectJoin = defectMetric
                ? " LEFT JOIN defect_report dr ON dl.kind='DECISION' AND dr.id=dl.source_id "
                : " LEFT JOIN defect_report dr ON dr.id=(SELECT MAX(dr0.id) FROM defect_report dr0"
                    + " WHERE dr0.production_job_id=pj.id AND (dr0.eye=oe.side OR dr0.eye='BOTH')) ";
        String warrantyJoin = defectMetric
                ? " LEFT JOIN warranty_request wr ON dl.kind='WARRANTY' AND wr.id=dl.source_id "
                : warrantyMetric
                ? " JOIN warranty_request wr ON wr.order_item_id=oi.id"
                    + " AND (wr.eye=oe.side OR (wr.eye='BOTH' AND oe.side='R')) "
                : " LEFT JOIN warranty_request wr ON wr.id=(SELECT MAX(wr0.id) FROM warranty_request wr0"
                    + " WHERE wr0.order_item_id=oi.id"
                    + " AND (wr0.eye=oe.side OR (wr0.eye='BOTH' AND oe.side='R'))) ";
        String sourceDate = sourceDateExpression(query.metric());
        String select = count ? "SELECT COUNT(*) " : """
                SELECT COALESCE(dr.id,wr.id,oe.id) AS id,DATE(%s) AS source_date,
                       o.order_code,d.dealer_code,lp.name_daisy AS product,oe.side,oe.sph,oe.cyl,
                       oe.axis,oe.add_power,oe.prism,oe.prism_base_in,oe.prism_base_out,
                       oe.prism_base_up,oe.prism_base_down,o.total_amount,pj.job_no,b.blank_code,
                       COALESCE(bri.name,ri.name) AS `index`,b.base,b.dia,br.name AS brand,
                       dg.name AS defect_group,ps.name AS detection_stage,ldisp.decision AS disposition,
                       oi.tint_type,oi.tint_density,oi.mirror_color,
                       (SELECT GROUP_CONCAT(s.name ORDER BY s.name SEPARATOR '\u001F')
                          FROM order_item_service ois JOIN additional_service s ON s.id=ois.additional_service_id
                         WHERE ois.order_item_id=oi.id) AS services
                """.formatted(sourceDate);
        String defectiveLenses = !defectMetric ? ""
                : "WITH " + ("defectMonth".equals(query.metric()) ? DEFECTIVE_LENS_BY_MONTH : DEFECTIVE_LENS) + " ";
        // A defect belongs to its own JOB; a warranty claim is shown with the last JOB of the lens.
        String jobJoin = defectMetric
                ? " LEFT JOIN production_job pj ON pj.id=COALESCE(dl.job_id,(SELECT MAX(jl0.production_job_id) FROM job_lens jl0"
                    + " WHERE jl0.order_eye_id=oe.id)) "
                : " LEFT JOIN production_job pj ON pj.order_item_id=oi.id " + (historicalAttempts ? "" : " AND pj.job_active=1 ");
        StringBuilder sql = new StringBuilder(defectiveLenses).append(select)
                .append(defectMetric ? " FROM defective_lens dl JOIN order_eye oe ON oe.id=dl.order_eye_id " : " FROM order_eye oe ")
                .append("""
                JOIN order_item oi ON oi.id=oe.order_item_id
                JOIN rx_order o ON o.id=oi.rx_order_id
                JOIN dealer d ON d.id=o.dealer_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id
                JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_material lm ON lm.id=lp.lens_material_id
                JOIN coating c ON c.id=lp.coating_id
                LEFT JOIN lens_color lc ON lc.id=lp.lens_color_id
                LEFT JOIN color_feature cf ON cf.id=lp.color_feature_id
                """).append(jobJoin).append("""
                LEFT JOIN job_lens jl ON jl.production_job_id=pj.id AND jl.order_eye_id=oe.id
                LEFT JOIN blank b ON b.id=jl.blank_id
                LEFT JOIN lens_material blm ON blm.id=b.lens_material_id
                LEFT JOIN refractive_index bri ON bri.id=b.refractive_index_id
                LEFT JOIN brand br ON br.id=b.brand_id
                """).append(defectJoin).append("""
                LEFT JOIN defect_code dc ON dc.id=dr.defect_code_id
                LEFT JOIN defect_group dg ON dg.id=%s
                LEFT JOIN production_stage ps ON ps.id=dr.responsible_stage_id
                LEFT JOIN lab_disposition ldisp ON ldisp.defect_report_id=dr.id
                """.formatted(defectMetric ? "dl.defect_group_id" : "dc.defect_group_id")).append(warrantyJoin).append(" WHERE (:lensGroup IS NULL OR lt.code=:lensGroup) ");
        sql.append(" AND ").append(sourceDate).append(" >= :from AND ")
                .append(sourceDate).append(" < :to ");
        if ("rx-technical".equals(query.screen())) {
            sql.append(" AND ").append(SUBMITTED_ORDER);
        }
        appendSourceMetric(sql, query);
        return sql.toString();
    }

    private void appendSourceMetric(StringBuilder sql, DashboardSourceQuery query) {
        String metric = query.metric();
        boolean hasKey = query.key() != null && !query.key().isBlank();
        switch (metric) {
            case "lenses" -> sql.append(" AND EXISTS (SELECT 1 FROM qc_inspection qi"
                    + " WHERE qi.job_lens_id=jl.id AND qi.checkpoint='QC2' AND qi.result='PASS')");
            case "revenue" -> sql.append(" AND ").append(DELIVERED_REVENUE);
            case "pairs" -> sql.append(" AND oi.pair_type='PAIR' AND ").append(DELIVERED_REVENUE);
            case "warranty", "defects", "orders", "eyes" -> { }
            case "warrantyResult" -> appendDimension(sql, hasKey, "COALESCE(wr.warranty_result,'PENDING')");
            case "month" -> sql.append(" AND EXISTS (SELECT 1 FROM qc_inspection qi"
                    + " WHERE qi.job_lens_id=jl.id AND qi.checkpoint='QC2' AND qi.result='PASS')"
                    + " AND (:key IS NULL OR (DATE_FORMAT(").append(sourceDateExpression(metric))
                    .append(",'%Y-%m')=SUBSTRING_INDEX(:key,'|',1)"
                    + " AND (LOCATE('|',:key)=0 OR lt.code=SUBSTRING_INDEX(:key,'|',-1))))");
            case "defectMonth" -> appendDimension(sql, hasKey, "DATE_FORMAT(dl.defect_at,'%Y-%m')");
            case "defectGroup" -> appendDimension(sql, hasKey, "dg.code");
            case "design" -> sql.append(" AND (:key IS NULL OR ld.name=:key) AND ").append(DELIVERED_REVENUE);
            case "alert" -> {
                appendDimension(sql, hasKey, "CONCAT(ld.name,'|',ri.name)");
                if (query.includedAlertGroups() != null) {
                    sql.append(query.includedAlertGroups().isEmpty() ? " AND 1=0"
                            : " AND CONCAT(ld.name,'|',ri.name) IN (:alertGroups)");
                }
            }
            case "row" -> appendDimension(sql, hasKey,
                    "COALESCE(" + attributeExpression(query.attribute()) + ",'N/A')");
            case "cell" -> appendDimension(sql, hasKey,
                    "CONCAT(COALESCE(" + attributeExpression(query.heatX())
                    + ",'N/A'),'|',COALESCE(" + attributeExpression(query.heatY()) + ",'N/A'))");
            case "blanks" -> sql.append(" AND b.id IS NOT NULL");
            case "remake" -> sql.append(" AND b.id IS NOT NULL AND pj.attempt_type='REMAKE'");
            case "indexBase" -> appendBlankDimension(sql, hasKey, "CONCAT(bri.name,'|',CAST(b.base AS CHAR))");
            case "dia" -> appendBlankDimension(sql, hasKey, "COALESCE(CAST(b.dia AS CHAR),'N/A')");
            case "add" -> appendBlankDimension(sql, hasKey, "COALESCE(CAST(b.add_power AS CHAR),'SV')");
            case "brand" -> appendBlankDimension(sql, hasKey, "br.name");
            case "family" -> appendBlankDimension(sql, hasKey, "CONCAT(bri.name,' / ',blm.name,' / ',b.blank_type)");
            case "index" -> appendDimension(sql, hasKey, "ri.name");
            case "power" -> appendDimension(sql, hasKey, "CONCAT(ri.name,'|',CASE"
                    + " WHEN oe.sph>3 THEN 'HYPEROPIA_HIGH' WHEN oe.sph>0 THEN 'HYPEROPIA'"
                    + " WHEN oe.sph>=-2 THEN 'MYOPIA_LIGHT' WHEN oe.sph>=-6 THEN 'MYOPIA_MODERATE'"
                    + " WHEN oe.sph>=-10 THEN 'MYOPIA_HIGH' ELSE 'MYOPIA_VERY_HIGH' END)");
            case "cyl" -> sql.append(hasKey ? " AND ri.name=SUBSTRING_INDEX(:key,'|',1)"
                    + " AND ABS(oe.cyl)>CAST(SUBSTRING_INDEX(:key,'|',-1) AS DECIMAL(5,2))" : " AND ABS(oe.cyl)>2");
            case "overSpec" -> sql.append(" AND oe.over_limit=1");
            case "smartThin" -> sql.append(" AND EXISTS (").append(SMART_THIN_LIMIT).append(")");
            case "smartThinOver" -> sql.append(" AND EXISTS (").append(SMART_THIN_OVER).append(")");
            case "MIRROR" -> sql.append(" AND EXISTS (").append(MIRROR_COATING).append(")");
            case "BLUE_RELAX_PHOTOCHROMIC" -> sql.append(" AND EXISTS (").append(BLUE_RELAX_PHOTOCHROMIC).append(")");
            case "prism", "prismPower", "prismBase" -> appendPrismMetric(sql, query.key());
            case "tint", "tintType" -> sql.append(" AND oi.tint_type IS NOT NULL AND (:key IS NULL OR :key=''"
                    + " OR oi.tint_type=:key OR CAST(oi.tint_density AS CHAR)=REPLACE(:key,'%',''))");
            case "tintDensity" -> sql.append(" AND oi.tint_density IS NOT NULL"
                    + " AND (:key IS NULL OR CAST(oi.tint_density AS CHAR)=REPLACE(:key,'%',''))");
            default -> throw new IllegalArgumentException("Unsupported dashboard metric: " + metric);
        }
    }

    private void appendDimension(StringBuilder sql, boolean hasKey, String expression) {
        if (hasKey) sql.append(" AND ").append(expression).append("=:key");
    }

    private void appendBlankDimension(StringBuilder sql, boolean hasKey, String expression) {
        sql.append(" AND b.id IS NOT NULL");
        appendDimension(sql, hasKey, expression);
    }

    private void appendPrismMetric(StringBuilder sql, String key) {
        sql.append(" AND COALESCE(oe.prism,0)<>0");
        if (key == null || key.isBlank()) return;
        switch (key) {
            case "BI" -> sql.append(" AND COALESCE(oe.prism_base_in,0)>0");
            case "BO" -> sql.append(" AND COALESCE(oe.prism_base_out,0)>0");
            case "BU" -> sql.append(" AND COALESCE(oe.prism_base_up,0)>0");
            case "BD" -> sql.append(" AND COALESCE(oe.prism_base_down,0)>0");
            case "0-1" -> sql.append(" AND ABS(oe.prism)<=1");
            case "1-3" -> sql.append(" AND ABS(oe.prism)>1 AND ABS(oe.prism)<=3");
            case ">3" -> sql.append(" AND ABS(oe.prism)>3");
            default -> sql.append(" AND CAST(oe.prism AS CHAR)=:key");
        }
    }

    private String sourceDateExpression(String metric) {
        if (DEFECT_METRICS.contains(metric)) return "dl.defect_at";
        return switch (metric) {
            case "lenses", "month" -> "(SELECT MIN(qi.inspected_at) FROM qc_inspection qi"
                    + " WHERE qi.job_lens_id=jl.id AND qi.checkpoint='QC2' AND qi.result='PASS'"
                    + " AND qi.inspected_at >= :from AND qi.inspected_at < :to)";
            case "revenue", "design", "pairs" -> SUCCESSFUL_DELIVERY_DATE;
            case "warranty", "warrantyResult" -> "wr.requested_at";
            case "blanks", "remake", "indexBase", "dia", "add", "brand", "family" -> "pj.approved_at";
            default -> "o.submitted_at";
        };
    }

    private Map<String, Object> sourceParams(DashboardSourceQuery query) {
        Map<String, Object> params = period(query.from(), query.to(), query.lensGroup());
        params.put("key", query.key() == null || query.key().isBlank() ? null : query.key());
        if (query.includedAlertGroups() != null) params.put("alertGroups", query.includedAlertGroups());
        return params;
    }
}
