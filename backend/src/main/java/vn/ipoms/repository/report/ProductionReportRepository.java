package vn.ipoms.repository.report;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ipoms.repository.report.ReportRows.AttributedDefects;
import vn.ipoms.repository.report.ReportRows.FirstPass;
import vn.ipoms.repository.report.ReportRows.QcCount;
import vn.ipoms.repository.report.ReportRows.StageRun;

/** Stage records, QC results and attributed defects (UC-LL-11, UC-AC-12, UC-AC-13). */
@Repository
public class ProductionReportRepository extends ReportQueries {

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

    private static final String STAGE_RUN_COLUMNS = """
            SELECT se.id,se.worker_id,e.employee_code,e.full_name,se.stage_id,ps.stage_no,ps.name AS stage_name,se.eye,
                   ps.is_batch AS batch_stage,se.status,se.is_rework AS rework,se.started_at,se.completed_at,se.ng_qty,
                   se.is_flagged AS flagged,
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
            """;

    /** Stage records of production workers completed in the period. */
    private static final String STAGE_RUNS = """
            FROM stage_execution se JOIN production_stage ps ON ps.id=se.stage_id
            JOIN production_job pj ON pj.id=se.production_job_id
            JOIN order_item oi ON oi.id=pj.order_item_id JOIN rx_order o ON o.id=oi.rx_order_id
            LEFT JOIN employee e ON e.id=se.worker_id LEFT JOIN coating_batch cb ON cb.id=se.coating_batch_id
            WHERE se.completed_at >= :from AND se.completed_at < :to
              AND (:stageId IS NULL OR se.stage_id=:stageId)
              AND (:employeeId IS NULL OR se.worker_id=:employeeId)
              AND %s
            """.formatted(BASE_ROLE_WORKER.formatted("se.worker_id"));

    private static final String NEWEST_FIRST = " ORDER BY se.completed_at DESC,se.id DESC ";

    public ProductionReportRepository(NamedParameterJdbcTemplate jdbc) {
        super(jdbc);
    }

    public List<StageRun> productionRows(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        return rows(StageRun.class, STAGE_RUN_COLUMNS + STAGE_RUNS + NEWEST_FIRST,
                runParams(from, to, stageId, employeeId));
    }

    /** One page of the records behind a figure of the statistics. */
    public List<StageRun> sourceRuns(LocalDate from, LocalDate to, Long stageId, Long employeeId, String metric,
            int limit, long offset) {
        Map<String, Object> params = runParams(from, to, stageId, employeeId);
        params.put("limit", limit);
        params.put("offset", offset);

        return rows(StageRun.class, STAGE_RUN_COLUMNS + STAGE_RUNS + " AND " + metricCondition(metric) + NEWEST_FIRST
                + "LIMIT :limit OFFSET :offset", params);
    }

    public long countSourceRuns(LocalDate from, LocalDate to, Long stageId, Long employeeId, String metric) {
        return number("SELECT COUNT(*) " + STAGE_RUNS + " AND " + metricCondition(metric),
                runParams(from, to, stageId, employeeId)).longValue();
    }

    /** All records of the period, whatever their status: the rows of an export. */
    public long countRuns(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        return number("SELECT COUNT(*) " + STAGE_RUNS, runParams(from, to, stageId, employeeId)).longValue();
    }

    /** The rules of WorkerOutputRules (finished, group, fast) as conditions; both must change together. */
    private static String metricCondition(String metric) {
        String finished = "se.status='FINISHED'";
        String newBlank = "pj.attempt_type IN ('REMAKE','WARRANTY_REMAKE')";

        return switch (metric.toLowerCase(Locale.ROOT)) {
            case "original" -> finished + " AND se.is_rework=0 AND NOT " + newBlank;
            case "rework" -> finished + " AND se.is_rework=1";
            case "remakes" -> finished + " AND se.is_rework=0 AND " + newBlank;
            case "fast" -> finished + " AND se.is_flagged=1";
            case "ng" -> "se.ng_qty>0";
            default -> finished;
        };
    }

    private Map<String, Object> runParams(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        Map<String, Object> params = period(from, to);
        params.put("stageId", stageId);
        params.put("employeeId", employeeId);

        return params;
    }

    /**
     * The lenses behind {@code OverviewReportRepository.produced}: QC2 passed in the period, one row per lens, in the
     * columns of productionRows.
     */
    public List<StageRun> producedLensRows(LocalDate from, LocalDate to, int limit, long offset) {
        Map<String, Object> params = period(from, to);
        params.put("limit", limit);
        params.put("offset", offset);

        return rows(StageRun.class, """
                SELECT passed.id,passed.inspected_by AS worker_id,e.employee_code,e.full_name,ps.id AS stage_id,ps.stage_no,
                       ps.name AS stage_name,COALESCE(ps.is_batch,0) AS batch_stage,'FINISHED' AS status,0 AS rework,
                       passed.inspected_at AS started_at,
                       passed.inspected_at AS completed_at,0 AS ng_qty,0 AS flagged,pj.job_no,pj.attempt_type,o.order_code,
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
                ORDER BY passed.inspected_at DESC,passed.id DESC LIMIT :limit OFFSET :offset
                """, params);
    }

    /**
     * "Lỗi quy cho thợ": defect reports naming a responsible worker, by worker and responsible stage, reported in the
     * period (reported_at, same half-open day range as the stage records). The reporter sets the worker (QC confirms or
     * changes the suggestion, a worker report keeps it, GBR-QC-07); the Lab Leader decision does not change it.
     */
    public List<AttributedDefects> attributedDefectRows(LocalDate from, LocalDate to, Long stageId, Long employeeId) {
        return rows(AttributedDefects.class, """
                SELECT dr.responsible_worker_id AS worker_id,e.employee_code,e.full_name,dr.responsible_stage_id AS stage_id,
                       ps.stage_no,ps.name AS stage_name,ps.is_batch AS batch_stage,COUNT(*) AS count
                FROM defect_report dr JOIN employee e ON e.id=dr.responsible_worker_id
                JOIN production_stage ps ON ps.id=dr.responsible_stage_id
                WHERE dr.responsible_worker_id IS NOT NULL
                  AND dr.reported_at >= :from AND dr.reported_at < :to
                  AND (:stageId IS NULL OR dr.responsible_stage_id=:stageId)
                  AND (:employeeId IS NULL OR dr.responsible_worker_id=:employeeId)
                  AND %s
                GROUP BY dr.responsible_worker_id,e.employee_code,e.full_name,dr.responsible_stage_id,ps.stage_no,ps.name,ps.is_batch
                ORDER BY dr.responsible_worker_id,ps.stage_no
                """.formatted(BASE_ROLE_WORKER.formatted("dr.responsible_worker_id")),
                runParams(from, to, stageId, employeeId));
    }

    public List<QcCount> qcRows(LocalDate from, LocalDate to) {
        return rows(QcCount.class, """
                SELECT qi.inspected_by AS employee_id,e.employee_code,e.full_name,qi.checkpoint,qi.result,COUNT(*) AS count
                FROM qc_inspection qi JOIN employee e ON e.id=qi.inspected_by
                WHERE qi.inspected_at >= :from AND qi.inspected_at < :to
                GROUP BY qi.inspected_by,e.employee_code,e.full_name,qi.checkpoint,qi.result
                """, period(from, to));
    }

    public FirstPass qcFirstPass(LocalDate from, LocalDate to) {
        return rows(FirstPass.class, """
                SELECT COUNT(*) AS inspected,
                       COALESCE(SUM(CASE WHEN ranked.result='PASS' THEN 1 ELSE 0 END),0) AS passed_first
                FROM (
                    SELECT qi.result,
                           ROW_NUMBER() OVER (PARTITION BY qi.job_lens_id,qi.checkpoint ORDER BY qi.inspected_at,qi.id) AS seq
                    FROM qc_inspection qi
                    WHERE qi.inspected_at >= :from AND qi.inspected_at < :to
                ) ranked
                WHERE ranked.seq=1
                """, period(from, to)).get(0);
    }
}
