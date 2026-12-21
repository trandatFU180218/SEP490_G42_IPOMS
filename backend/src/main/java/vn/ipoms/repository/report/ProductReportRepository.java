package vn.ipoms.repository.report;

import static vn.ipoms.repository.report.ReportSql.DEFECTIVE_LENS;
import static vn.ipoms.repository.report.ReportSql.DELIVERED_REVENUE;
import static vn.ipoms.repository.report.ReportSql.PRODUCT_LENSES;
import static vn.ipoms.repository.report.ReportSql.SUCCESSFUL_DELIVERY_DATE;
import static vn.ipoms.repository.report.ReportSql.attributeExpression;

import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.HeatFigures;
import vn.ipoms.repository.report.ReportRows.ProductFigures;

/** Sales and defect figures per lens attribute (UC-DR-02, GBR-DR-05). */
@Repository
public class ProductReportRepository extends ReportQueries {

    public ProductReportRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    /**
     * Sales come from the orders delivered in the period, the defect rate from the lenses produced in it and warranty cases
     * from the requests created in it (GBR-DR-03), so every column adds up to its tile of the overview.
     */
    public List<ProductFigures> productRows(LocalDate from, LocalDate to, String attribute,
            String lensGroup) {
        String expression = attributeExpression(attribute);
        String sql = "WITH " + DEFECTIVE_LENS + """

                SELECT COALESCE(%1$s,'N/A') AS value,SUM(pf.sold) AS sold,SUM(pf.pairs) AS pairs,SUM(pf.revenue) AS revenue,
                       SUM(pf.lenses) AS lenses,SUM(pf.defects) AS defects,SUM(pf.warranty_cases) AS warranty_cases
                FROM (
                    SELECT i.lens_product_id,
                      SUM(CASE WHEN i.pair_type='PAIR' THEN i.quantity*2 ELSE i.quantity END) AS sold,
                      SUM(CASE WHEN i.pair_type='PAIR' THEN i.quantity ELSE 0 END) AS pairs,
                      SUM(i.line_total) AS revenue,0 AS lenses,0 AS defects,0 AS warranty_cases
                    FROM order_item i JOIN rx_order o ON o.id=i.rx_order_id
                    WHERE %2$s AND %3$s >= :from AND %3$s < :to
                    GROUP BY i.lens_product_id
                    UNION ALL
                    SELECT pl.lens_product_id,0,0,0,pl.lenses,pl.defects,0 FROM (%4$s) pl
                    UNION ALL
                    SELECT i.lens_product_id,0,0,0,0,0,COUNT(*)
                    FROM warranty_request wr JOIN order_item i ON i.id=wr.order_item_id
                    WHERE wr.requested_at >= :from AND wr.requested_at < :to
                    GROUP BY i.lens_product_id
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
        return rows(ProductFigures.class, sql, period(from, to, lensGroup));
    }

    public List<HeatFigures> heatRows(LocalDate from, LocalDate to, String x, String y,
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
        return rows(HeatFigures.class, sql, period(from, to, lensGroup));
    }
}
