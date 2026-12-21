package vn.ipoms.repository.report;

import static vn.ipoms.repository.report.ReportSql.BLUE_RELAX_PHOTOCHROMIC;
import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS;
import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS_BY_MONTH;
import static vn.ipoms.repository.report.ReportSql.DELIVERED_REVENUE;
import static vn.ipoms.repository.report.ReportSql.LENS_GROUP;
import static vn.ipoms.repository.report.ReportSql.MIRROR_COATING;
import static vn.ipoms.repository.report.ReportSql.POLARISED_LENS;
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
import vn.ipoms.entity.enums.DashboardMetric;
import vn.ipoms.entity.enums.DashboardMetric.Basis;
import vn.ipoms.repository.report.ReportRows.SourceLens;

/** Orders, lenses and JOBs behind a dashboard figure (UC-DR-01 step 6.1 and the like). */
@Repository
public class DashboardSourceRepository extends ReportQueries {

    public DashboardSourceRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    /** What to list. {@code key} is a bound value; the attributes only choose between fixed columns. */
    public record DashboardSourceQuery(LocalDate from, LocalDate to, String lensGroup, DashboardMetric metric,
            String key, String attribute, String heatX, String heatY, Set<String> includedAlertGroups) {
        public DashboardSourceQuery(LocalDate from, LocalDate to, String lensGroup, DashboardMetric metric, String key,
                String attribute, String heatX, String heatY) {
            this(from, to, lensGroup, metric, key, attribute, heatX, heatY, null);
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

    private String sourceSql(DashboardSourceQuery query, boolean count) {
        Basis basis = query.metric().getBasis();
        boolean defectMetric = basis == Basis.DEFECTIVE_LENS;
        boolean warrantyMetric = basis == Basis.WARRANTY_REQUESTED;
        boolean historicalAttempts = basis == Basis.QC2_PASSED || basis == Basis.JOB_APPROVED;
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
        String sourceDate = sourceDateExpression(basis);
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
                : "WITH " + (query.metric() == DashboardMetric.DEFECT_MONTH ? DEFECTIVE_LENS_BY_MONTH : DEFECTIVE_LENS)
                + " ";

        // One row per lens. Produced lenses and used blanks: each attempt made its own lens. A defect belongs to its
        // own JOB, a warranty claim to the last JOB of the lens. Everything else shows the active JOB that holds this
        // eye: after a one-eye Remake the order line has two active JOBs, one per eye.
        String jobJoin = defectMetric
                ? " LEFT JOIN production_job pj ON pj.id=COALESCE(dl.job_id,(SELECT MAX(jl0.production_job_id) FROM job_lens jl0"
                    + " WHERE jl0.order_eye_id=oe.id)) "
                : historicalAttempts ? " LEFT JOIN production_job pj ON pj.order_item_id=oi.id "
                : " LEFT JOIN production_job pj ON pj.id=(SELECT MAX(pj0.id) FROM production_job pj0"
                    + " JOIN job_lens jl0 ON jl0.production_job_id=pj0.id WHERE jl0.order_eye_id=oe.id AND pj0.job_active=1) ";
        StringBuilder sql = new StringBuilder(defectiveLenses).append(select)
                .append(defectMetric ? " FROM defective_lens dl JOIN order_eye oe ON oe.id=dl.order_eye_id "
                : " FROM order_eye oe ")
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
                """.formatted(defectMetric ? "dl.defect_group_id" : "dc.defect_group_id")).append(warrantyJoin)
                .append(" WHERE (:lensGroup IS NULL OR lt.code=:lensGroup) AND ").append(sourceDate)
                .append(" >= :from AND ")
                .append(sourceDate).append(" < :to ");

        if (query.metric().getScreen() == DashboardMetric.Screen.RX_TECHNICAL) {
            sql.append(" AND ").append(SUBMITTED_ORDER);
        }

        sql.append(" AND ").append(metricCondition(query));
        return sql.toString();
    }

    private static final String PASSED_QC2 = "EXISTS (SELECT 1 FROM qc_inspection qi"
            + " WHERE qi.job_lens_id=jl.id AND qi.checkpoint='QC2' AND qi.result='PASS')";
    private static final String POWER_RANGE = """
            CASE WHEN oe.sph>3 THEN 'HYPEROPIA_HIGH' WHEN oe.sph>0 THEN 'HYPEROPIA'
                 WHEN oe.sph>=-2 THEN 'MYOPIA_LIGHT' WHEN oe.sph>=-6 THEN 'MYOPIA_MODERATE'
                 WHEN oe.sph>=-10 THEN 'MYOPIA_HIGH' ELSE 'MYOPIA_VERY_HIGH' END""";
    private static final String TINT_DENSITY_IS_KEY = "CAST(oi.tint_density AS CHAR)=REPLACE(:key,'%','')";

    /**
     * Rows of the figure and, when an item was clicked, of that item. No default branch: a new figure must be decided
     * here.
     */
    private String metricCondition(DashboardSourceQuery query) {
        boolean hasKey = query.key() != null && !query.key().isBlank();
        return switch (query.metric()) {
            case WARRANTY, DEFECTS, ORDERS, EYES -> "1=1";
            case LENSES -> PASSED_QC2;
            case REVENUE -> DELIVERED_REVENUE;
            case PAIRS -> "oi.pair_type='PAIR' AND " + DELIVERED_REVENUE;
            case WARRANTY_RESULT -> item(hasKey, "COALESCE(wr.warranty_result,'PENDING')");
            case MONTH -> PASSED_QC2 + (hasKey ? " AND DATE_FORMAT(" + sourceDateExpression(Basis.QC2_PASSED)
                    + ",'%Y-%m')=SUBSTRING_INDEX(:key,'|',1)"
                    + " AND (LOCATE('|',:key)=0 OR " + LENS_GROUP + "=SUBSTRING_INDEX(:key,'|',-1))" : "");
            case DEFECT_MONTH -> item(hasKey, "DATE_FORMAT(dl.defect_at,'%Y-%m')");
            case DEFECT_GROUP -> item(hasKey, "dg.code");
            case DESIGN -> item(hasKey, "ld.name") + " AND " + DELIVERED_REVENUE;
            case ALERT -> alertCondition(query, hasKey);

            case PRODUCT_ROW -> item(hasKey, attribute(query.attribute()));
            case HEAT_CELL -> item(hasKey, "CONCAT(" + attribute(query.heatX()) + ",'|'," + attribute(query.heatY())
                    + ")");

            case BLANKS -> "b.id IS NOT NULL";
            case REMAKE -> "b.id IS NOT NULL AND pj.attempt_type='REMAKE'";
            case INDEX_BASE -> blankItem(hasKey, "CONCAT(bri.name,'|',CAST(b.base AS CHAR))");
            case DIA -> blankItem(hasKey, "COALESCE(CAST(b.dia AS CHAR),'N/A')");
            case ADD -> blankItem(hasKey, "COALESCE(CAST(b.add_power AS CHAR),'SV')");
            case BRAND -> blankItem(hasKey, "br.name");
            case FAMILY -> blankItem(hasKey, "CONCAT(bri.name,' / ',blm.name,' / ',b.blank_type)");

            case INDEX -> item(hasKey, "ri.name");
            case POWER -> item(hasKey, "CONCAT(ri.name,'|'," + POWER_RANGE + ")");
            case CYL -> hasKey ? "ri.name=SUBSTRING_INDEX(:key,'|',1)"
                    + " AND ABS(oe.cyl)>CAST(SUBSTRING_INDEX(:key,'|',-1) AS DECIMAL(5,2))" : "ABS(oe.cyl)>2";
            case OVER_SPEC -> "oe.over_limit=1";
            case SMART_THIN -> "EXISTS (" + SMART_THIN_LIMIT + ")";
            case SMART_THIN_OVER -> "EXISTS (" + SMART_THIN_OVER + ")";
            case MIRROR -> "EXISTS (" + MIRROR_COATING + ")";
            case BLUE_RELAX_PHOTOCHROMIC -> "EXISTS (" + BLUE_RELAX_PHOTOCHROMIC + ")";
            case POLARIZED -> "EXISTS (" + POLARISED_LENS + ")";
            case PRISM, PRISM_POWER, PRISM_BASE -> "COALESCE(oe.prism,0)<>0"
                    + (hasKey ? " AND " + prismItem(query.key()) : "");
            case TINT, TINT_TYPE -> "oi.tint_type IS NOT NULL"
                    + (hasKey ? " AND (oi.tint_type=:key OR " + TINT_DENSITY_IS_KEY + ")" : "");
            case TINT_DENSITY -> "oi.tint_density IS NOT NULL" + (hasKey ? " AND " + TINT_DENSITY_IS_KEY : "");
        };
    }

    private static String item(boolean hasKey, String expression) {
        return hasKey ? expression + "=:key" : "1=1";
    }

    private static String blankItem(boolean hasKey, String expression) {
        return "b.id IS NOT NULL AND " + item(hasKey, expression);
    }

    private static String attribute(String name) {
        return "COALESCE(" + attributeExpression(name) + ",'N/A')";
    }

    private static String alertCondition(DashboardSourceQuery query, boolean hasKey) {
        String group = "CONCAT(ld.name,'|',ri.name)";
        String condition = item(hasKey, group);

        if (query.includedAlertGroups() == null) {
            return condition;
        }

        return condition + (query.includedAlertGroups().isEmpty() ? " AND 1=0" : " AND " + group
                + " IN (:alertGroups)");
    }

    private static String prismItem(String key) {
        return switch (key) {
            case "BI" -> "COALESCE(oe.prism_base_in,0)>0";
            case "BO" -> "COALESCE(oe.prism_base_out,0)>0";
            case "BU" -> "COALESCE(oe.prism_base_up,0)>0";
            case "BD" -> "COALESCE(oe.prism_base_down,0)>0";
            case "0-1" -> "ABS(oe.prism)<=1";
            case "1-3" -> "ABS(oe.prism)>1 AND ABS(oe.prism)<=3";
            case ">3" -> "ABS(oe.prism)>3";
            default -> "CAST(oe.prism AS CHAR)=:key";
        };
    }

    private String sourceDateExpression(Basis basis) {
        return switch (basis) {
            case DEFECTIVE_LENS -> "dl.defect_at";
            case QC2_PASSED -> "(SELECT MIN(qi.inspected_at) FROM qc_inspection qi"
                    + " WHERE qi.job_lens_id=jl.id AND qi.checkpoint='QC2' AND qi.result='PASS'"
                    + " AND qi.inspected_at >= :from AND qi.inspected_at < :to)";
            case DELIVERED -> SUCCESSFUL_DELIVERY_DATE;
            case WARRANTY_REQUESTED -> "wr.requested_at";
            case JOB_APPROVED -> "pj.approved_at";
            case SUBMITTED -> "o.submitted_at";
        };
    }

    private Map<String, Object> sourceParams(DashboardSourceQuery query) {
        Map<String, Object> params = period(query.from(), query.to(), query.lensGroup());
        params.put("key", query.key() == null || query.key().isBlank() ? null : query.key());

        if (query.includedAlertGroups() != null) {
            params.put("alertGroups", query.includedAlertGroups());
        }

        return params;
    }
}
