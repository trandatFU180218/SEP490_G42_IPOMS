package vn.ipoms.repository.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AnalyticsRepository {
    private final NamedParameterJdbcTemplate jdbc;
    // First successful shipment is the revenue event. Later warranty shipments do not book it again.
    private static final String SUCCESSFUL_DELIVERY_DATE = """
            (SELECT MIN(dv.delivered_at) FROM delivery dv
              JOIN delivery_item di ON di.delivery_id=dv.id
              JOIN order_item delivered_item ON delivered_item.id=di.order_item_id
             WHERE delivered_item.rx_order_id=o.id AND dv.status='SUCCESS')
            """.strip();
    private static final String DELIVERED_REVENUE = """
            EXISTS (SELECT 1 FROM order_status os WHERE os.id=o.order_status_id
                     AND os.code='SUCCESS_DELIVERY')
            AND (o.warranty_request_id IS NULL
                 OR EXISTS (SELECT 1 FROM warranty_request wr
                             WHERE wr.id=o.warranty_request_id AND wr.warranty_result='CHARGEABLE'))
            """.strip();
    // V11 marks the Smart Thin limits as the design-specific limits in technical_limit.
    private static final String SMART_THIN_LIMIT = """
            SELECT 1 FROM technical_limit tl
             WHERE tl.lens_type_id=lp.lens_type_id AND tl.refractive_index_id=lp.refractive_index_id
               AND tl.lens_design_id=lp.lens_design_id AND tl.is_active=1
            """.strip();
    private static final String SMART_THIN_OVER = SMART_THIN_LIMIT
            + " AND ABS(oe.sph)+ABS(COALESCE(oe.cyl,0))>tl.mcomp";

    // GBR-DR-07: services are recognised by their flags in the catalog, never by code or display name.
    private static final String ITEM_SERVICE = """
            SELECT 1 FROM order_item_service ois JOIN additional_service s ON s.id=ois.additional_service_id
             WHERE ois.order_item_id=oe.order_item_id""";
    /** The over-spec service was charged on the order line. */
    private static final String OVER_SPEC_CHARGED = ITEM_SERVICE + " AND s.is_mandatory_over_limit=1 AND ois.unit_price>0";
    private static final String MIRROR_COATING = ITEM_SERVICE + " AND s.is_mirror_coating=1";
    /** Blue Relax is the service whose rule requires a photochromic lens; the lens of the line must be one. */
    private static final String BLUE_RELAX_PHOTOCHROMIC = ITEM_SERVICE + "\n" + """
             AND EXISTS (SELECT 1 FROM service_rule sr WHERE sr.additional_service_id=s.id AND sr.photochromic_required=1)
             AND EXISTS (SELECT 1 FROM color_feature pcf WHERE pcf.id=lp.color_feature_id AND pcf.is_photochromic=1)""";

    /** GBR-DR-07: technical statistics count submitted orders only. */
    private static final String SUBMITTED_ORDER = """
            NOT EXISTS (SELECT 1 FROM order_status os WHERE os.id=o.order_status_id
                         AND os.code IN ('DRAFT','RETURNED','CANCELLED'))
            """.strip();

    /**
     * The defective lenses of the period (GBR-DR-03), one row per lens: a lens with a Rework or Remake decided in the period,
     * and a lens claimed in the period whose fault QC attributed to the factory. A lens decided several times counts once,
     * with the defect of its latest decision. Reports without a decision and "-BH" orders are not defects by themselves.
     */
    private static final String DEFECTIVE_LENS = defectiveLens("");
    /** Same, one row per lens and month: a lens decided in two months counts in both. */
    private static final String DEFECTIVE_LENS_BY_MONTH = defectiveLens(",DATE_FORMAT(event.defect_at,'%Y-%m')");

    private static String defectiveLens(String alsoPer) {
        return """
                defective_lens AS (
                    SELECT ranked.* FROM (
                        SELECT event.*, ROW_NUMBER() OVER (PARTITION BY event.kind,event.job_id,event.order_eye_id""" + alsoPer + """

                                 ORDER BY event.defect_at DESC,event.source_id DESC) AS latest
                        FROM (
                            SELECT 'DECISION' AS kind,dr.id AS source_id,dr.production_job_id AS job_id,jl.order_eye_id,
                                   ld.decided_at AS defect_at,dc.defect_group_id
                            FROM lab_disposition ld JOIN defect_report dr ON dr.id=ld.defect_report_id
                            JOIN defect_code dc ON dc.id=dr.defect_code_id
                            JOIN job_lens jl ON jl.production_job_id=dr.production_job_id
                            JOIN order_eye deye ON deye.id=jl.order_eye_id AND (ld.eye='BOTH' OR ld.eye=deye.side)
                            WHERE ld.decision IN ('REWORK','REMAKE') AND ld.decided_at >= :from AND ld.decided_at < :to
                            UNION ALL
                            SELECT 'WARRANTY',claim.id,NULL,weye.id,claim.requested_at,claim.defect_group_id
                            FROM warranty_request claim
                            JOIN order_eye weye ON weye.order_item_id=claim.order_item_id AND (claim.eye='BOTH' OR claim.eye=weye.side)
                            WHERE claim.fault_attribution='FACTORY' AND claim.requested_at >= :from AND claim.requested_at < :to
                        ) event
                    ) ranked WHERE ranked.latest=1
                )""";
    }

    /** Lenses produced (QC2 passed) and defective lenses of the period per lens product: both sides of the defect rate. */
    private static final String PRODUCT_LENSES = """
            SELECT oi.lens_product_id,COUNT(DISTINCT qi.job_lens_id) AS lenses,0 AS defects
            FROM qc_inspection qi JOIN job_lens jl ON jl.id=qi.job_lens_id
            JOIN production_job pj ON pj.id=jl.production_job_id JOIN order_item oi ON oi.id=pj.order_item_id
            WHERE qi.checkpoint='QC2' AND qi.result='PASS' AND qi.inspected_at >= :from AND qi.inspected_at < :to
            GROUP BY oi.lens_product_id
            UNION ALL
            SELECT oi.lens_product_id,0,COUNT(*)
            FROM defective_lens dl JOIN order_eye oe ON oe.id=dl.order_eye_id JOIN order_item oi ON oi.id=oe.order_item_id
            GROUP BY oi.lens_product_id
            """.strip();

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

    public long produced(LocalDate from, LocalDate to, String lensGroup) {
        return number("""
                SELECT COUNT(DISTINCT qi.job_lens_id) FROM qc_inspection qi
                JOIN job_lens jl ON jl.id=qi.job_lens_id
                JOIN production_job pj ON pj.id=jl.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE qi.checkpoint='QC2' AND qi.result='PASS'
                  AND qi.inspected_at >= :from AND qi.inspected_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                """, period(from, to, lensGroup)).longValue();
    }

    public BigDecimal revenue(LocalDate from, LocalDate to, String lensGroup) {
        if (lensGroup == null) {
            return decimal("""
                    SELECT COALESCE(SUM(o.total_amount),0) FROM rx_order o
                    WHERE %s AND %s >= :from AND %s < :to
                    """.formatted(DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE, SUCCESSFUL_DELIVERY_DATE), period(from, to));
        }
        return decimal("""
                SELECT COALESCE(SUM(i.line_total),0) FROM order_item i
                JOIN rx_order o ON o.id=i.rx_order_id
                JOIN lens_product lp ON lp.id=i.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE %s AND %s >= :from AND %s < :to
                  AND lt.code=:lensGroup
                """.formatted(DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE, SUCCESSFUL_DELIVERY_DATE), period(from, to, lensGroup));
    }

    public long deliveredPairs(LocalDate from, LocalDate to, String lensGroup) {
        return number("""
                SELECT COALESCE(SUM(CASE WHEN i.pair_type='PAIR' THEN i.quantity ELSE 0 END),0)
                FROM order_item i JOIN rx_order o ON o.id=i.rx_order_id
                JOIN lens_product lp ON lp.id=i.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE %s AND %s >= :from AND %s < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                """.formatted(DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE, SUCCESSFUL_DELIVERY_DATE), period(from, to, lensGroup)).longValue();
    }

    public long warrantyCases(LocalDate from, LocalDate to, String lensGroup) {
        return number("""
                SELECT COUNT(*) FROM warranty_request wr
                JOIN order_item oi ON oi.id=wr.order_item_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE wr.requested_at >= :from AND wr.requested_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                """, period(from, to, lensGroup)).longValue();
    }

    public long defectiveLenses(LocalDate from, LocalDate to, String lensGroup) {
        return number("WITH " + DEFECTIVE_LENS + """

                SELECT COUNT(*) FROM defective_lens dl JOIN order_eye oe ON oe.id=dl.order_eye_id
                JOIN order_item oi ON oi.id=oe.order_item_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                """, period(from, to, lensGroup)).longValue();
    }

    public List<Map<String, Object>> warrantyByResult(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("""
                SELECT COALESCE(wr.warranty_result,'PENDING') AS `key`,
                       COALESCE(wr.warranty_result,'Pending') AS name, COUNT(*) AS count
                FROM warranty_request wr JOIN order_item oi ON oi.id=wr.order_item_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE wr.requested_at >= :from AND wr.requested_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                GROUP BY wr.warranty_result ORDER BY count DESC
                """, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> monthlyDefects(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("WITH " + DEFECTIVE_LENS_BY_MONTH + """
                , monthly AS (
                    SELECT DATE_FORMAT(qi.inspected_at,'%Y-%m') AS month_key,
                           COUNT(DISTINCT CASE WHEN qi.checkpoint='QC2' AND qi.result='PASS'
                                               THEN qi.job_lens_id END) AS lenses, 0 AS defects
                    FROM qc_inspection qi JOIN job_lens jl ON jl.id=qi.job_lens_id
                    JOIN production_job pj ON pj.id=jl.production_job_id
                    JOIN order_item oi ON oi.id=pj.order_item_id
                    JOIN lens_product lp ON lp.id=oi.lens_product_id
                    JOIN lens_type lt ON lt.id=lp.lens_type_id
                    WHERE qi.inspected_at >= :from AND qi.inspected_at < :to
                      AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                    GROUP BY DATE_FORMAT(qi.inspected_at,'%Y-%m')
                    UNION ALL
                    SELECT DATE_FORMAT(dl.defect_at,'%Y-%m'), 0, COUNT(*)
                    FROM defective_lens dl JOIN order_eye oe ON oe.id=dl.order_eye_id
                    JOIN order_item oi ON oi.id=oe.order_item_id
                    JOIN lens_product lp ON lp.id=oi.lens_product_id
                    JOIN lens_type lt ON lt.id=lp.lens_type_id
                    WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                    GROUP BY DATE_FORMAT(dl.defect_at,'%Y-%m')
                )
                SELECT month_key AS `month`, SUM(lenses) AS lenses, SUM(defects) AS defects
                FROM monthly GROUP BY month_key ORDER BY month_key
                """, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> defectGroups(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("WITH " + DEFECTIVE_LENS + """

                SELECT dg.code AS `key`, dg.name,
                       COUNT(CASE WHEN :lensGroup IS NULL OR lt.code=:lensGroup THEN dl.order_eye_id END) AS count
                FROM defect_group dg LEFT JOIN defective_lens dl ON dl.defect_group_id=dg.id
                LEFT JOIN order_eye oe ON oe.id=dl.order_eye_id
                LEFT JOIN order_item oi ON oi.id=oe.order_item_id
                LEFT JOIN lens_product lp ON lp.id=oi.lens_product_id
                LEFT JOIN lens_type lt ON lt.id=lp.lens_type_id
                GROUP BY dg.id,dg.code,dg.name ORDER BY dg.code
                """, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> revenueByDesign(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("""
                SELECT ld.name AS design, COALESCE(SUM(i.line_total),0) AS revenue
                FROM order_item i JOIN rx_order o ON o.id=i.rx_order_id
                JOIN lens_product lp ON lp.id=i.lens_product_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE %s AND %s >= :from AND %s < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                GROUP BY ld.id,ld.name ORDER BY revenue DESC
                """.formatted(DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE, SUCCESSFUL_DELIVERY_DATE), period(from, to, lensGroup));
    }

    public List<Map<String, Object>> outputByGroup(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("""
                SELECT DATE_FORMAT(qi.inspected_at,'%Y-%m') AS month,lt.code AS lens_group,
                       COUNT(DISTINCT qi.job_lens_id) AS count
                FROM qc_inspection qi JOIN job_lens jl ON jl.id=qi.job_lens_id
                JOIN production_job pj ON pj.id=jl.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE qi.checkpoint='QC2' AND qi.result='PASS'
                  AND qi.inspected_at >= :from AND qi.inspected_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                GROUP BY DATE_FORMAT(qi.inspected_at,'%Y-%m'),lt.code ORDER BY month
                """, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> designIndexDefects(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("WITH " + DEFECTIVE_LENS + """

                SELECT ld.name AS design,ri.name AS `index`,SUM(pl.lenses) AS lenses,SUM(pl.defects) AS defects
                FROM (""" + PRODUCT_LENSES + """
                ) pl JOIN lens_product lp ON lp.id=pl.lens_product_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                GROUP BY ld.name,ri.name ORDER BY ld.name,ri.name
                """, period(from, to, lensGroup));
    }

    /** Sales figures come from the orders delivered in the period, the defect rate from the lenses produced in it. */
    public List<Map<String, Object>> productRows(LocalDate from, LocalDate to, String attribute,
            String lensGroup) {
        String expression = attributeExpression(attribute);
        String sql = "WITH " + DEFECTIVE_LENS + """

                SELECT COALESCE(%1$s,'N/A') AS value,SUM(pf.sold) AS sold,SUM(pf.pairs) AS pairs,SUM(pf.revenue) AS revenue,
                       SUM(pf.lenses) AS lenses,SUM(pf.defects) AS defects,SUM(pf.warranty_cases) AS warranty_cases
                FROM (
                    SELECT i.lens_product_id,
                      SUM(CASE WHEN i.pair_type='PAIR' THEN i.quantity*2 ELSE i.quantity END) AS sold,
                      SUM(CASE WHEN i.pair_type='PAIR' THEN i.quantity ELSE 0 END) AS pairs,
                      SUM(i.line_total) AS revenue,0 AS lenses,0 AS defects,
                      SUM((SELECT COUNT(*) FROM warranty_request wr
                        WHERE wr.order_item_id=i.id AND wr.requested_at >= :from AND wr.requested_at < :to)) AS warranty_cases
                    FROM order_item i JOIN rx_order o ON o.id=i.rx_order_id
                    WHERE %2$s AND %3$s >= :from AND %3$s < :to
                    GROUP BY i.lens_product_id
                    UNION ALL
                    SELECT pl.lens_product_id,0,0,0,pl.lenses,pl.defects,0 FROM (%4$s) pl
                ) pf JOIN lens_product lp ON lp.id=pf.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id
                JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_material lm ON lm.id=lp.lens_material_id
                JOIN coating c ON c.id=lp.coating_id
                LEFT JOIN lens_color lc ON lc.id=lp.lens_color_id
                LEFT JOIN color_feature cf ON cf.id=lp.color_feature_id
                WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                GROUP BY %1$s ORDER BY sold DESC,value
                """.formatted(expression, DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE, PRODUCT_LENSES);
        return jdbc.queryForList(sql, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> heatRows(LocalDate from, LocalDate to, String x, String y,
            String lensGroup) {
        String sql = "WITH " + DEFECTIVE_LENS + """

                SELECT COALESCE(%1$s,'N/A') AS x, COALESCE(%2$s,'N/A') AS y,
                       SUM(pl.lenses) AS lenses,SUM(pl.defects) AS defects
                FROM (%3$s) pl JOIN lens_product lp ON lp.id=pl.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id
                JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_material lm ON lm.id=lp.lens_material_id
                JOIN coating c ON c.id=lp.coating_id
                LEFT JOIN lens_color lc ON lc.id=lp.lens_color_id
                LEFT JOIN color_feature cf ON cf.id=lp.color_feature_id
                WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                GROUP BY %1$s,%2$s ORDER BY x,y
                """.formatted(attributeExpression(x), attributeExpression(y), PRODUCT_LENSES);
        return jdbc.queryForList(sql, period(from, to, lensGroup));
    }

    public List<Map<String, Object>> blankRows(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("""
                SELECT ri.name AS `index`, CAST(b.base AS CHAR) AS base, b.dia,
                       CAST(b.add_power AS CHAR) AS add_power, br.name AS brand,
                       CONCAT(ri.name,' / ',lm.name,' / ',b.blank_type) AS family,
                       COUNT(jl.id) AS used,
                       SUM(CASE WHEN pj.attempt_type='REMAKE' THEN 1 ELSE 0 END) AS remake
                FROM job_lens jl JOIN production_job pj ON pj.id=jl.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                JOIN blank b ON b.id=jl.blank_id JOIN refractive_index ri ON ri.id=b.refractive_index_id
                JOIN lens_material lm ON lm.id=b.lens_material_id JOIN brand br ON br.id=b.brand_id
                WHERE pj.approved_at >= :from AND pj.approved_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                GROUP BY ri.name,b.base,b.dia,b.add_power,br.name,lm.name,b.blank_type
                ORDER BY ri.name,b.base,b.dia,b.add_power,br.name,lm.name,b.blank_type
                """, period(from, to, lensGroup));
    }

    public LocalDate firstBlankDate() {
        return jdbc.query("SELECT MIN(DATE(pj.approved_at)) FROM job_lens jl JOIN production_job pj ON pj.id=jl.production_job_id",
                rs -> rs.next() && rs.getDate(1) != null ? rs.getDate(1).toLocalDate() : null);
    }

    public List<Map<String, Object>> rxRows(LocalDate from, LocalDate to, String lensGroup) {
        return jdbc.queryForList("""
                SELECT o.id AS order_id, oe.id AS eye_id, ri.name AS `index`, oe.sph,oe.cyl,
                       oe.prism,oe.prism_base_in,oe.prism_base_out,oe.prism_base_up,oe.prism_base_down,
                       oe.over_limit, i.tint_type,i.tint_density,lt.code AS lens_type,c.name AS coating,
                       EXISTS (%s) AS smart_thin,
                       EXISTS (%s) AS smart_thin_over,
                       EXISTS (%s) AS over_spec_charged,
                       EXISTS (%s) AS mirror_coating,
                       EXISTS (%s) AS blue_relax_photochromic
                FROM order_eye oe JOIN order_item i ON i.id=oe.order_item_id JOIN rx_order o ON o.id=i.rx_order_id
                JOIN lens_product lp ON lp.id=i.lens_product_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id JOIN coating c ON c.id=lp.coating_id
                WHERE o.submitted_at >= :from AND o.submitted_at < :to
                  AND %s
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                ORDER BY o.id,oe.id
                """.formatted(SMART_THIN_LIMIT, SMART_THIN_OVER, OVER_SPEC_CHARGED, MIRROR_COATING,
                BLUE_RELAX_PHOTOCHROMIC, SUBMITTED_ORDER), period(from, to, lensGroup));
    }

    /**
     * Worker statistics count only production workers (decided 10/12), never inferred from department or position:
     * an employee whose web account has the base role WORKER (the seeded role or a custom role built on it), or an
     * employee with no web account at all, who signs in at the stations with code + PIN (Report 3, Employee; chosen
     * 10/12). {@code %s} is the employee id column.
     */
    private static final String BASE_ROLE_WORKER = """
            EXISTS (SELECT 1 FROM employee we
                     WHERE we.id=%s
                       AND (we.user_id IS NULL
                            OR EXISTS (SELECT 1 FROM user_role wur JOIN role wr ON wr.id=wur.role_id
                                       LEFT JOIN role wbr ON wbr.id=wr.base_role_id
                                        WHERE wur.user_id=we.user_id AND COALESCE(wbr.code, wr.code)='WORKER')))""";

    public List<Map<String, Object>> productionRows(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        Map<String,Object> p = period(from, to); p.put("stageId", stageId); p.put("employeeId", employeeId);
        return jdbc.queryForList("""
                SELECT se.id,se.worker_id,e.employee_code,e.full_name,se.stage_id,ps.stage_no,ps.name AS stage_name,se.eye,
                       ps.is_batch,se.status,se.is_rework,se.started_at,se.completed_at,se.ng_qty,se.is_flagged,
                       pj.job_no,pj.attempt_type,o.order_code,cb.batch_code,
                       (SELECT qi.result FROM qc_inspection qi
                         JOIN job_lens qjl ON qjl.id=qi.job_lens_id
                        WHERE qjl.production_job_id=pj.id
                        ORDER BY qi.inspected_at DESC,qi.id DESC LIMIT 1) AS qc_result,
                       COALESCE(NULLIF((SELECT COUNT(*) FROM job_lens ljl JOIN order_eye loe ON loe.id=ljl.order_eye_id
                                         WHERE ljl.production_job_id=pj.id
                                           AND (se.eye IS NULL OR se.eye='BOTH' OR loe.side=se.eye)),0),
                                CASE WHEN se.eye IN ('R','L') THEN 1
                                     WHEN oi.pair_type='PAIR' THEN oi.quantity*2 ELSE oi.quantity END) AS quantity,
                       COALESCE(se.std_minutes_applied,0) AS standard_minutes
                FROM stage_execution se JOIN production_stage ps ON ps.id=se.stage_id
                JOIN production_job pj ON pj.id=se.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id JOIN rx_order o ON o.id=oi.rx_order_id
                LEFT JOIN employee e ON e.id=se.worker_id LEFT JOIN coating_batch cb ON cb.id=se.coating_batch_id
                WHERE se.completed_at >= :from AND se.completed_at < :to
                  AND (:stageId IS NULL OR se.stage_id=:stageId)
                  AND (:employeeId IS NULL OR se.worker_id=:employeeId)
                  AND %s
                ORDER BY se.completed_at DESC,se.id DESC
                """.formatted(BASE_ROLE_WORKER.formatted("se.worker_id")), p);
    }

    /** The lenses behind {@link #produced}: QC2 passed in the period, one row per lens, in the columns of productionRows. */
    public List<Map<String, Object>> producedLensRows(LocalDate from, LocalDate to) {
        return jdbc.queryForList("""
                SELECT passed.id,passed.inspected_by AS worker_id,e.employee_code,e.full_name,ps.id AS stage_id,ps.stage_no,
                       ps.name AS stage_name,ps.is_batch,'FINISHED' AS status,0 AS is_rework,passed.inspected_at AS started_at,
                       passed.inspected_at AS completed_at,0 AS ng_qty,0 AS is_flagged,pj.job_no,pj.attempt_type,o.order_code,
                       NULL AS batch_code,passed.result AS qc_result,1 AS quantity,NULL AS standard_minutes
                FROM (SELECT qi.*,ROW_NUMBER() OVER (PARTITION BY qi.job_lens_id ORDER BY qi.inspected_at,qi.id) AS pass_no
                        FROM qc_inspection qi
                       WHERE qi.checkpoint='QC2' AND qi.result='PASS' AND qi.inspected_at >= :from AND qi.inspected_at < :to) passed
                JOIN job_lens jl ON jl.id=passed.job_lens_id JOIN production_job pj ON pj.id=jl.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id JOIN rx_order o ON o.id=oi.rx_order_id
                LEFT JOIN employee e ON e.id=passed.inspected_by
                LEFT JOIN production_stage ps ON ps.id=(SELECT MAX(st.stage_id) FROM production_step st
                                                         WHERE st.is_qc_step=1 AND st.name='QC2')
                WHERE passed.pass_no=1
                ORDER BY passed.inspected_at DESC,passed.id DESC
                """, period(from, to));
    }

    /**
     * "Lỗi quy cho thợ": defect reports naming a responsible worker, by worker and responsible stage, reported in the period
     * (reported_at, same half-open day range as the stage records). The reporter sets the worker (QC confirms or changes the
     * suggestion, a worker report keeps it, GBR-QC-07); the Lab Leader decision does not change it.
     */
    public List<Map<String, Object>> attributedDefectRows(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        Map<String,Object> p = period(from, to); p.put("stageId", stageId); p.put("employeeId", employeeId);
        return jdbc.queryForList("""
                SELECT dr.responsible_worker_id AS worker_id,e.employee_code,e.full_name,dr.responsible_stage_id AS stage_id,
                       ps.stage_no,ps.name AS stage_name,ps.is_batch,COUNT(*) AS count
                FROM defect_report dr JOIN employee e ON e.id=dr.responsible_worker_id
                JOIN production_stage ps ON ps.id=dr.responsible_stage_id
                WHERE dr.responsible_worker_id IS NOT NULL
                  AND dr.reported_at >= :from AND dr.reported_at < :to
                  AND (:stageId IS NULL OR dr.responsible_stage_id=:stageId)
                  AND (:employeeId IS NULL OR dr.responsible_worker_id=:employeeId)
                  AND %s
                GROUP BY dr.responsible_worker_id,e.employee_code,e.full_name,dr.responsible_stage_id,ps.stage_no,ps.name,ps.is_batch
                ORDER BY dr.responsible_worker_id,ps.stage_no
                """.formatted(BASE_ROLE_WORKER.formatted("dr.responsible_worker_id")), p);
    }

    public List<Map<String, Object>> qcRows(LocalDate from, LocalDate to) {
        return jdbc.queryForList("""
                SELECT qi.inspected_by AS employee_id,e.employee_code,e.full_name,qi.checkpoint,qi.result,COUNT(*) AS count
                FROM qc_inspection qi JOIN employee e ON e.id=qi.inspected_by
                WHERE qi.inspected_at >= :from AND qi.inspected_at < :to
                GROUP BY qi.inspected_by,e.employee_code,e.full_name,qi.checkpoint,qi.result
                """, period(from, to));
    }

    public Map<String, Object> qcFirstPass(LocalDate from, LocalDate to) {
        List<Map<String,Object>> rows = jdbc.queryForList("""
                SELECT COUNT(*) AS inspected,
                       COALESCE(SUM(CASE WHEN ranked.result='PASS' THEN 1 ELSE 0 END),0) AS passed_first
                FROM (
                    SELECT qi.result,
                           ROW_NUMBER() OVER (PARTITION BY qi.job_lens_id,qi.checkpoint ORDER BY qi.inspected_at,qi.id) AS seq
                    FROM qc_inspection qi
                    WHERE qi.inspected_at >= :from AND qi.inspected_at < :to
                ) ranked
                WHERE ranked.seq=1
                """, period(from, to));
        return rows.isEmpty() ? Map.of("inspected", 0L, "passed_first", 0L) : rows.get(0);
    }

    public List<Map<String, Object>> dashboardSources(DashboardSourceQuery query, int limit, long offset) {
        Map<String,Object> params = sourceParams(query);
        params.put("limit", limit);
        params.put("offset", offset);
        return jdbc.queryForList(sourceSql(query, false) +
                " ORDER BY source_date DESC, oe.id DESC, pj.id DESC, id DESC LIMIT :limit OFFSET :offset", params);
    }

    public long dashboardSourceCount(DashboardSourceQuery query) {
        Number value = jdbc.queryForObject(sourceSql(query, true), sourceParams(query), Number.class);
        return value == null ? 0 : value.longValue();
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
                       COALESCE(bri.name,lri.name) AS `index`,b.base,b.dia,br.name AS brand,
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
                JOIN refractive_index lri ON lri.id=lp.refractive_index_id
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
                appendDimension(sql, hasKey, "CONCAT(ld.name,'|',lri.name)");
                if (query.includedAlertGroups() != null) {
                    sql.append(query.includedAlertGroups().isEmpty() ? " AND 1=0"
                            : " AND CONCAT(ld.name,'|',lri.name) IN (:alertGroups)");
                }
            }
            case "row" -> appendDimension(sql, hasKey,
                    "COALESCE(" + sourceAttributeExpression(query.attribute()) + ",'N/A')");
            case "cell" -> appendDimension(sql, hasKey,
                    "CONCAT(COALESCE(" + sourceAttributeExpression(query.heatX())
                    + ",'N/A'),'|',COALESCE(" + sourceAttributeExpression(query.heatY()) + ",'N/A'))");
            case "blanks" -> sql.append(" AND b.id IS NOT NULL");
            case "remake" -> sql.append(" AND b.id IS NOT NULL AND pj.attempt_type='REMAKE'");
            case "indexBase" -> appendBlankDimension(sql, hasKey, "CONCAT(bri.name,'|',CAST(b.base AS CHAR))");
            case "dia" -> appendBlankDimension(sql, hasKey, "COALESCE(CAST(b.dia AS CHAR),'N/A')");
            case "add" -> appendBlankDimension(sql, hasKey, "COALESCE(CAST(b.add_power AS CHAR),'SV')");
            case "brand" -> appendBlankDimension(sql, hasKey, "br.name");
            case "family" -> appendBlankDimension(sql, hasKey, "CONCAT(bri.name,' / ',blm.name,' / ',b.blank_type)");
            case "index" -> appendDimension(sql, hasKey, "lri.name");
            case "power" -> appendDimension(sql, hasKey, "CONCAT(lri.name,'|',CASE"
                    + " WHEN oe.sph>3 THEN 'HYPEROPIA_HIGH' WHEN oe.sph>0 THEN 'HYPEROPIA'"
                    + " WHEN oe.sph>=-2 THEN 'MYOPIA_LIGHT' WHEN oe.sph>=-6 THEN 'MYOPIA_MODERATE'"
                    + " WHEN oe.sph>=-10 THEN 'MYOPIA_HIGH' ELSE 'MYOPIA_VERY_HIGH' END)");
            case "cyl" -> sql.append(hasKey ? " AND lri.name=SUBSTRING_INDEX(:key,'|',1)"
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

    private Map<String,Object> sourceParams(DashboardSourceQuery query) {
        Map<String,Object> params = period(query.from(), query.to(), query.lensGroup());
        params.put("key", query.key() == null || query.key().isBlank() ? null : query.key());
        if (query.includedAlertGroups() != null) params.put("alertGroups", query.includedAlertGroups());
        return params;
    }

    public List<Map<String, Object>> dashboardSources(LocalDate from, LocalDate to, String lensGroup,
            int limit, long offset) {
        Map<String,Object> p = period(from, to, lensGroup); p.put("limit", limit); p.put("offset", offset);
        return jdbc.queryForList("""
                SELECT oe.id,DATE(o.submitted_at) AS date,o.order_code,d.dealer_code,lp.name_daisy AS product,
                       oe.side,oe.sph,oe.cyl,oe.axis,oe.add_power,oe.prism,o.total_amount,
                       pj.job_no,b.blank_code,ri.name AS `index`,b.base,b.dia,br.name AS brand
                FROM order_eye oe JOIN order_item oi ON oi.id=oe.order_item_id JOIN rx_order o ON o.id=oi.rx_order_id
                JOIN dealer d ON d.id=o.dealer_id JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                LEFT JOIN production_job pj ON pj.order_item_id=oi.id AND pj.job_active=1
                LEFT JOIN job_lens jl ON jl.production_job_id=pj.id AND jl.order_eye_id=oe.id
                LEFT JOIN blank b ON b.id=jl.blank_id LEFT JOIN refractive_index ri ON ri.id=b.refractive_index_id
                LEFT JOIN brand br ON br.id=b.brand_id
                WHERE o.submitted_at >= :from AND o.submitted_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                ORDER BY o.submitted_at DESC LIMIT :limit OFFSET :offset
                """, p);
    }

    public long dashboardSourceCount(LocalDate from, LocalDate to, String lensGroup) {
        return number("""
                SELECT COUNT(*) FROM order_eye oe JOIN order_item oi ON oi.id=oe.order_item_id
                JOIN rx_order o ON o.id=oi.rx_order_id
                JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE o.submitted_at >= :from AND o.submitted_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                """, period(from, to, lensGroup)).longValue();
    }

    private Number number(String sql, Map<String,Object> params) {
        Number value = jdbc.queryForObject(sql, params, Number.class);
        return value == null ? 0 : value;
    }

    private BigDecimal decimal(String sql, Map<String,Object> params) {
        BigDecimal value = jdbc.queryForObject(sql, params, BigDecimal.class);
        return value == null ? BigDecimal.ZERO : value;
    }

    private Map<String,Object> period(LocalDate from, LocalDate to) {
        Map<String,Object> p = new HashMap<>(); p.put("from", from.atStartOfDay()); p.put("to", to.plusDays(1).atStartOfDay()); return p;
    }
    private Map<String,Object> period(LocalDate from, LocalDate to, String lensGroup) {
        Map<String,Object> p = period(from, to); p.put("lensGroup", lensGroup); return p;
    }

    private String attributeExpression(String attribute) {
        return switch (attribute == null ? "LENS_TYPE" : attribute.toUpperCase()) {
            case "DESIGN" -> "ld.name";
            case "INDEX" -> "ri.name";
            case "MATERIAL" -> "lm.name";
            case "COLOR" -> "lc.name";
            case "FEATURE" -> "cf.name";
            case "COATING" -> "c.name";
            default -> "lt.code";
        };
    }

    private String sourceAttributeExpression(String attribute) {
        return switch (attribute == null ? "LENS_TYPE" : attribute.toUpperCase()) {
            case "DESIGN" -> "ld.name";
            case "INDEX" -> "lri.name";
            case "MATERIAL" -> "lm.name";
            case "COLOR" -> "lc.name";
            case "FEATURE" -> "cf.name";
            case "COATING" -> "c.name";
            default -> "lt.code";
        };
    }
}
