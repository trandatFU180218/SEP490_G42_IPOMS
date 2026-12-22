package vn.ipoms.repository.report;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.BlankUsage;

/** Blanks recorded on JOBs (UC-DR-03, GBR-DR-06). */
@Repository
public class BlankReportRepository extends ReportQueries {

    public BlankReportRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    public List<BlankUsage> blankRows(LocalDate from, LocalDate to, String lensGroup) {
        return rows(BlankUsage.class, """
                SELECT ri.name AS `index`, CAST(b.base AS CHAR) AS base, b.dia,
                       CAST(b.add_power AS CHAR) AS add_power, br.name AS brand,
                       CONCAT(ri.name,' / ',lm.name,' / ',b.blank_type) AS family,
                       COUNT(jl.id) AS used,
                       SUM(CASE WHEN %s THEN 1 ELSE 0 END) AS remake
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
                """.formatted(ReportSql.NEW_BLANK_JOB), period(from, to, lensGroup));
    }

    public LocalDate firstBlankDate() {
        return value(LocalDate.class,
                "SELECT MIN(DATE(pj.approved_at)) FROM job_lens jl JOIN production_job pj ON pj.id=jl.production_job_id", Map.of());
    }
}
