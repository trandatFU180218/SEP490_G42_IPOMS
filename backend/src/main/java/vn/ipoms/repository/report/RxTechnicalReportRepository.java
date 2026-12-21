package vn.ipoms.repository.report;

import static vn.ipoms.repository.report.ReportSql.BLUE_RELAX_PHOTOCHROMIC;
import static vn.ipoms.repository.report.ReportSql.MIRROR_COATING;
import static vn.ipoms.repository.report.ReportSql.OVER_SPEC_CHARGED;
import static vn.ipoms.repository.report.ReportSql.POLARISED_LENS;
import static vn.ipoms.repository.report.ReportSql.SMART_THIN_LIMIT;
import static vn.ipoms.repository.report.ReportSql.SMART_THIN_OVER;
import static vn.ipoms.repository.report.ReportSql.SUBMITTED_ORDER;

import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.RxEye;

/** Eyes of the submitted orders (UC-DR-04, GBR-DR-07). */
@Repository
public class RxTechnicalReportRepository extends ReportQueries {

    public RxTechnicalReportRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    public List<RxEye> rxRows(LocalDate from, LocalDate to, String lensGroup) {
        return rows(RxEye.class, """
                SELECT o.id AS order_id, oe.id AS eye_id, ri.name AS `index`, oe.sph,oe.cyl,
                       oe.prism,oe.prism_base_in,oe.prism_base_out,oe.prism_base_up,oe.prism_base_down,
                       oe.over_limit, i.tint_type,i.tint_density,lt.code AS lens_type,c.name AS coating,
                       EXISTS (%s) AS smart_thin,
                       EXISTS (%s) AS smart_thin_over,
                       EXISTS (%s) AS over_spec_charged,
                       EXISTS (%s) AS mirror_coating,
                       EXISTS (%s) AS blue_relax_photochromic,
                       EXISTS (%s) AS polarised
                FROM order_eye oe JOIN order_item i ON i.id=oe.order_item_id JOIN rx_order o ON o.id=i.rx_order_id
                JOIN lens_product lp ON lp.id=i.lens_product_id JOIN refractive_index ri ON ri.id=lp.refractive_index_id
                JOIN lens_type lt ON lt.id=lp.lens_type_id JOIN coating c ON c.id=lp.coating_id
                WHERE o.submitted_at >= :from AND o.submitted_at < :to
                  AND %s
                  AND (:lensGroup IS NULL OR lt.code=:lensGroup)
                ORDER BY o.id,oe.id
                """.formatted(SMART_THIN_LIMIT, SMART_THIN_OVER, OVER_SPEC_CHARGED, MIRROR_COATING,
                BLUE_RELAX_PHOTOCHROMIC, POLARISED_LENS, SUBMITTED_ORDER), period(from, to, lensGroup));
    }
}
