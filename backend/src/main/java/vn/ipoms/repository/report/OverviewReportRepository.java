package vn.ipoms.repository.report;

import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS;
import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS_BY_MONTH;
import static vn.ipoms.repository.report.ReportSql.DELIVERED_REVENUE;
import static vn.ipoms.repository.report.ReportSql.LENS_GROUP;
import static vn.ipoms.repository.report.ReportSql.PRODUCT_LENSES;
import static vn.ipoms.repository.report.ReportSql.SUCCESSFUL_DELIVERY_DATE;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.DesignIndexDefects;
import vn.ipoms.repository.report.ReportRows.DesignRevenue;
import vn.ipoms.repository.report.ReportRows.MonthDefects;
import vn.ipoms.repository.report.ReportRows.MonthOutput;
import vn.ipoms.repository.report.ReportRows.NamedCount;

/** Figures of the overview dashboard (UC-DR-01, GBR-DR-03 / 04). */
@Repository
public class OverviewReportRepository extends ReportQueries {

    public OverviewReportRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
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

    public List<NamedCount> warrantyByResult(LocalDate from, LocalDate to, String lensGroup) {
        return rows(NamedCount.class, """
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

    public List<MonthDefects> monthlyDefects(LocalDate from, LocalDate to, String lensGroup) {
        return rows(MonthDefects.class, "WITH " + DEFECTIVE_LENS_BY_MONTH + """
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

    public List<NamedCount> defectGroups(LocalDate from, LocalDate to, String lensGroup) {
        return rows(NamedCount.class, "WITH " + DEFECTIVE_LENS + """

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

    public List<DesignRevenue> revenueByDesign(LocalDate from, LocalDate to, String lensGroup) {
        return rows(DesignRevenue.class, """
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

    public List<MonthOutput> outputByGroup(LocalDate from, LocalDate to, String lensGroup) {
        return rows(MonthOutput.class, """
                SELECT DATE_FORMAT(qi.inspected_at,'%%Y-%%m') AS month,%1$s AS lens_group,
                       COUNT(DISTINCT qi.job_lens_id) AS count
                FROM qc_inspection qi JOIN job_lens jl ON jl.id=qi.job_lens_id
                JOIN production_job pj ON pj.id=jl.production_job_id
                JOIN order_item oi ON oi.id=pj.order_item_id JOIN lens_product lp ON lp.id=oi.lens_product_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE qi.checkpoint='QC2' AND qi.result='PASS'
                  AND qi.inspected_at >= :from AND qi.inspected_at < :to
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                GROUP BY DATE_FORMAT(qi.inspected_at,'%%Y-%%m'),lt.code ORDER BY month
                """.formatted(LENS_GROUP), period(from, to, lensGroup));
    }

    public List<DesignIndexDefects> designIndexDefects(LocalDate from, LocalDate to, String lensGroup) {
        return rows(DesignIndexDefects.class, "WITH " + DEFECTIVE_LENS + """

                SELECT ld.name AS design,ri.name AS `index`,SUM(pl.lenses) AS lenses,SUM(pl.defects) AS defects
                FROM (""" + PRODUCT_LENSES + """
                ) pl JOIN lens_product lp ON lp.id=pl.lens_product_id
                JOIN lens_design ld ON ld.id=lp.lens_design_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id
                WHERE :lensGroup IS NULL OR lt.code=:lensGroup
                GROUP BY ld.name,ri.name ORDER BY ld.name,ri.name
                """, period(from, to, lensGroup));
    }
}
