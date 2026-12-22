package vn.ipoms.repository.report;

import java.util.Arrays;
import java.util.stream.Collectors;

import vn.ipoms.entity.enums.LensGroup;

/**
 * SQL conditions used by more than one report query, so that a screen, its source list and its export follow one
 * definition. Aliases expected by the conditions: o = rx_order, oe = order_eye, lp = lens_product; the period is :from
 * (inclusive) and :to (exclusive).
 */
final class ReportSql {

    // First successful shipment is the revenue event. Later warranty shipments do not book it again.
    static final String SUCCESSFUL_DELIVERY_DATE = """
            (SELECT MIN(dv.delivered_at) FROM delivery dv
              JOIN delivery_item di ON di.delivery_id=dv.id
              JOIN order_item delivered_item ON delivered_item.id=di.order_item_id
             WHERE delivered_item.rx_order_id=o.id AND dv.status='SUCCESS')
            """.strip();

    static final String DELIVERED_REVENUE = """
            EXISTS (SELECT 1 FROM order_status os WHERE os.id=o.order_status_id
                     AND os.code='SUCCESS_DELIVERY')
            AND (o.warranty_request_id IS NULL
                 OR EXISTS (SELECT 1 FROM warranty_request wr
                             WHERE wr.id=o.warranty_request_id AND wr.warranty_result='CHARGEABLE'))
            """.strip();

    // V11 marks the Smart Thin limits as the design-specific limits in technical_limit.
    static final String SMART_THIN_LIMIT = """
            SELECT 1 FROM technical_limit tl
             WHERE tl.lens_type_id=lp.lens_type_id AND tl.refractive_index_id=lp.refractive_index_id
               AND tl.lens_design_id=lp.lens_design_id AND tl.is_active=1
            """.strip();

    static final String SMART_THIN_OVER = SMART_THIN_LIMIT
            + " AND ABS(oe.sph)+ABS(COALESCE(oe.cyl,0))>tl.mcomp";

    // GBR-DR-07: services are recognised by their flags in the catalog, never by code or display name.
    private static final String ITEM_SERVICE = """
            SELECT 1 FROM order_item_service ois JOIN additional_service s ON s.id=ois.additional_service_id
             WHERE ois.order_item_id=oe.order_item_id""";

    /** The over-spec service was charged on the order line. */
    static final String OVER_SPEC_CHARGED = ITEM_SERVICE + " AND s.is_mandatory_over_limit=1 AND ois.unit_price>0";

    static final String MIRROR_COATING = ITEM_SERVICE + " AND s.is_mirror_coating=1";

    /** Blue Relax is the service whose rule requires a photochromic lens; the lens of the line must be one. */
    static final String BLUE_RELAX_PHOTOCHROMIC = ITEM_SERVICE + "\n" + """
             AND EXISTS (SELECT 1 FROM service_rule sr WHERE sr.additional_service_id=s.id AND sr.photochromic_required=1)
             AND EXISTS (SELECT 1 FROM color_feature pcf WHERE pcf.id=lp.color_feature_id AND pcf.is_photochromic=1)""";

    /** The catalog has photochromic and polarised features only, so a feature that is not photochromic is polarised. */
    static final String POLARISED_LENS =
            "SELECT 1 FROM color_feature pcf WHERE pcf.id=lp.color_feature_id AND pcf.is_photochromic=0";

    /** Dashboard group of the lens type {@code lt}; a type without a group keeps its own code. */
    static final String LENS_GROUP = Arrays.stream(LensGroup.values())
            .map(group -> " WHEN '" + group.getLensTypeCode() + "' THEN '" + group.name() + "'")
            .collect(Collectors.joining("", "CASE lt.code", " ELSE lt.code END"));

    /** The JOB made lenses again on new blanks: a Remake in production or a warranty remake ("-BH" order). */
    static final String NEW_BLANK_JOB = "pj.attempt_type IN ('REMAKE','WARRANTY_REMAKE')";

    /** GBR-DR-07: technical statistics count submitted orders only. */
    static final String SUBMITTED_ORDER = """
            NOT EXISTS (SELECT 1 FROM order_status os WHERE os.id=o.order_status_id
                         AND os.code IN ('DRAFT','RETURNED','CANCELLED'))
            """.strip();

    /**
     * The defective lenses of the period (GBR-DR-03), one row per lens: a lens with a Rework or Remake decided in the
     * period, and a lens claimed in the period whose fault QC attributed to the factory. A lens decided several times
     * counts once, with the defect of its latest decision. Reports without a decision and "-BH" orders are not defects
     * by themselves.
     */
    static final String DEFECTIVE_LENS = defectiveLens("");

    /** Same, one row per lens and month: a lens decided in two months counts in both. */
    static final String DEFECTIVE_LENS_BY_MONTH = defectiveLens(",DATE_FORMAT(event.defect_at,'%Y-%m')");

    /**
     * Revenue per line of the orders delivered in the period (GBR-DR-03): the frozen order total (services included,
     * after discount, VAT included) shared by line amount in whole VND. The last line takes the remainder, so every
     * grouping of the lines adds up to the total of the orders.
     */
    static final String LINE_REVENUE = """
            line_revenue AS (
                SELECT share.order_item_id,share.lens_product_id,
                       CASE WHEN share.from_last=1 THEN share.total_amount
                                 -SUM(share.amount) OVER (PARTITION BY share.rx_order_id)+share.amount
                            ELSE share.amount END AS revenue
                FROM (
                    SELECT i.id AS order_item_id,i.lens_product_id,i.rx_order_id,o.total_amount,
                           COALESCE(FLOOR(o.total_amount*i.line_total/NULLIF(SUM(i.line_total) OVER (PARTITION BY i.rx_order_id),0)),0)
                               AS amount,
                           ROW_NUMBER() OVER (PARTITION BY i.rx_order_id ORDER BY i.line_no DESC) AS from_last
                    FROM order_item i JOIN rx_order o ON o.id=i.rx_order_id
                    WHERE %1$s AND %2$s >= :from AND %2$s < :to
                ) share
            )""".formatted(DELIVERED_REVENUE, SUCCESSFUL_DELIVERY_DATE);

    /**
     * Lenses produced (QC2 passed) and defective lenses of the period per lens product: both sides of the defect rate.
     */
    static final String PRODUCT_LENSES = """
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

    private ReportSql() {
    }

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

    /** Column of a product attribute; unknown names fall back to the lens type, so the text is never user input. */
    static String attributeExpression(String attribute) {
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
}
