package vn.ipoms.service.report.impl;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.report.StageStatisticsRow;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsRow;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.service.report.WorkerOutputRules;
import vn.ipoms.service.report.WorkerStatisticsService;

/**
 * UC-LL-11: per worker and per stage, from the same stage records and defect reports as Production Statistics
 * (AnalyticsRepository) and the same rules (WorkerOutputRules). Lab Leader figures on top: defect rate
 * (attributed defects / output) and average minutes per finished stage record.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkerStatisticsServiceImpl implements WorkerStatisticsService {

    /** UC-LL-11 Exc 5.2. */
    private static final int MAX_RANGE_MONTHS = 12;

    private final AnalyticsRepository analytics;
    private final ProductionStageRepository productionStageRepository;

    @Override
    public WorkerStatisticsResponse getStatistics(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new AppException(ErrorCode.INVALID_DATE_RANGE);
        if (to.isAfter(from.plusMonths(MAX_RANGE_MONTHS))) throw new AppException(ErrorCode.REPORT_RANGE_TOO_LONG, MAX_RANGE_MONTHS);
        List<Map<String, Object>> rows = analytics.productionRows(from, to, null, null);
        List<Map<String, Object>> defects = analytics.attributedDefectRows(from, to, null, null);
        Map<Long, List<Map<String, Object>>> rowsByWorker = group(rows, "worker_id");
        Map<Long, List<Map<String, Object>>> defectsByWorker = group(defects, "worker_id");
        Map<Long, List<Map<String, Object>>> rowsByStage = group(rows, "stage_id");

        List<StageStatisticsRow> stageRows = new ArrayList<>();
        for (ProductionStage st : productionStageRepository.findAllByOrderByStageNoAsc()) {
            var shared = WorkerOutputRules.Shared.of(rowsByStage.getOrDefault(st.getId(), List.of()), List.of());
            stageRows.add(StageStatisticsRow.builder()
                    .stage(JobStageResponse.builder().id(st.getId()).stageCode("STAGE_" + st.getStageNo())
                            .stageName(st.getName()).seqNo(st.getStageNo()).stageNo(st.getStageNo()).build())
                    .output((int) shared.output())
                    .ngQty((int) shared.ngQty())
                    .build());
        }

        List<WorkerStatisticsRow> workerRows = new ArrayList<>();
        long totalMinutes = 0;
        long totalTimed = 0;
        // A worker who only has attributed defects in the period still has a row, so the rows add up to the totals.
        Set<Long> workerIds = new LinkedHashSet<>(rowsByWorker.keySet());
        workerIds.addAll(defectsByWorker.keySet());
        for (Long workerId : workerIds) {
            List<Map<String, Object>> workerRowsOf = rowsByWorker.getOrDefault(workerId, List.of());
            List<Map<String, Object>> workerDefects = defectsByWorker.getOrDefault(workerId, List.of());
            var shared = WorkerOutputRules.Shared.of(workerRowsOf, workerDefects);
            long minutes = 0;
            long timed = 0;
            for (var row : workerRowsOf) {
                LocalDateTime start = WorkerOutputRules.dateTime(row, "started_at");
                LocalDateTime end = WorkerOutputRules.dateTime(row, "completed_at");
                if (WorkerOutputRules.finished(row) && start != null && end != null) {
                    minutes += Math.max(0, Duration.between(start, end).toMinutes());
                    timed++;
                }
            }
            totalMinutes += minutes;
            totalTimed += timed;
            Map<String, Object> sample = workerRowsOf.isEmpty() ? workerDefects.get(0) : workerRowsOf.get(0);
            workerRows.add(WorkerStatisticsRow.builder()
                    .employeeId(workerId)
                    .employeeCode(WorkerOutputRules.text(sample, "employee_code"))
                    .name(WorkerOutputRules.text(sample, "full_name"))
                    .output((int) shared.output())
                    .originalQty((int) shared.original())
                    .reworkQty((int) shared.rework())
                    .remakeQty((int) shared.remake())
                    .ngQty((int) shared.ngQty())
                    .attributedDefects((int) shared.attributedDefects())
                    .defectRate(shared.output() > 0 ? (double) shared.attributedDefects() / shared.output() : null)
                    .avgMinutesPerLens(timed > 0 ? (double) minutes / timed : null)
                    .fastFlagCount((int) shared.fastFinishes())
                    .build());
        }

        // Totals over every record and defect report of the period, as the TOTAL row of Production Statistics.
        var total = WorkerOutputRules.Shared.of(rows, defects);
        return WorkerStatisticsResponse.builder()
                .from(from.toString())
                .to(to.toString())
                .totalOutput((int) total.output())
                .totalNg((int) total.ngQty())
                .totalAttributedDefects((int) total.attributedDefects())
                .avgMinutesPerLens(totalTimed > 0 ? (double) totalMinutes / totalTimed : null)
                .stages(stageRows)
                .workers(workerRows)
                .build();
    }

    private static Map<Long, List<Map<String, Object>>> group(List<Map<String, Object>> rows, String key) {
        return rows.stream().filter(r -> r.get(key) != null)
                .collect(Collectors.groupingBy(r -> WorkerOutputRules.longValue(r, key), LinkedHashMap::new, Collectors.toList()));
    }
}
