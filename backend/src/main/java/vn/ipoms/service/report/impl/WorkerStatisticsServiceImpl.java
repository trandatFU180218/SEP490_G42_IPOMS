package vn.ipoms.service.report.impl;

import java.time.LocalDate;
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
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.report.ProductionReportRepository;
import vn.ipoms.repository.report.ReportRows.AttributedDefects;
import vn.ipoms.repository.report.ReportRows.StageRun;
import vn.ipoms.service.report.WorkerOutputRules;
import vn.ipoms.service.report.WorkerOutputRules.Shared;
import vn.ipoms.service.report.WorkerStatisticsService;

/**
 * UC-LL-11: per worker and per stage, from the same stage records and defect reports as Production Statistics
 * (ProductionReportRepository) and the same rules (WorkerOutputRules). Lab Leader figures on top: defect rate
 * (attributed defects / output) and average minutes per finished stage record.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkerStatisticsServiceImpl implements WorkerStatisticsService {

    /** UC-LL-11 Exc 5.2. */
    private static final int MAX_RANGE_MONTHS = 12;

    private final ProductionReportRepository production;
    private final ProductionStageRepository productionStageRepository;

    @Override
    public WorkerStatisticsResponse getStatistics(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new AppException(ErrorCode.INVALID_DATE_RANGE);
        }

        if (to.isAfter(from.plusMonths(MAX_RANGE_MONTHS))) {
            throw new AppException(ErrorCode.REPORT_RANGE_TOO_LONG, MAX_RANGE_MONTHS);
        }

        List<StageRun> runs = production.productionRows(from, to, null, null);
        List<AttributedDefects> defects = production.attributedDefectRows(from, to, null, null);

        // Totals over every record and defect report of the period, as the TOTAL row of Production Statistics.
        var total = Shared.of(runs, defects);
        return WorkerStatisticsResponse.builder()
                .from(from.toString())
                .to(to.toString())
                .totalOutput((int) total.output())
                .totalNg((int) total.ngQty())
                .totalAttributedDefects((int) total.attributedDefects())
                .avgMinutesPerLens(averageMinutes(runs))
                .stages(stageRows(runs))
                .workers(workerRows(runs, defects))
                .build();
    }

    private List<StageStatisticsRow> stageRows(List<StageRun> runs) {
        Map<Long, List<StageRun>> byStage = runs.stream().collect(Collectors.groupingBy(StageRun::stageId));
        return productionStageRepository.findAllByOrderByStageNoAsc().stream().map(stage -> {
            var shared = Shared.of(byStage.getOrDefault(stage.getId(), List.of()), List.of());
            return StageStatisticsRow.builder()
                    .stage(JobStageResponse.builder().id(stage.getId()).stageCode("STAGE_" + stage.getStageNo())
                            .stageName(stage.getName()).seqNo(stage.getStageNo()).stageNo(stage.getStageNo()).build())
                    .output((int) shared.output())
                    .ngQty((int) shared.ngQty())
                    .build();
        }).toList();
    }

    /** A worker who only has attributed defects in the period still has a row, so the rows add up to the totals. */
    private static List<WorkerStatisticsRow> workerRows(List<StageRun> runs, List<AttributedDefects> defects) {
        Map<Long, List<StageRun>> runsByWorker = runs.stream()
                .collect(Collectors.groupingBy(StageRun::workerId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, List<AttributedDefects>> defectsByWorker = defects.stream()
                .collect(Collectors.groupingBy(AttributedDefects::workerId, LinkedHashMap::new, Collectors.toList()));
        Set<Long> workerIds = new LinkedHashSet<>(runsByWorker.keySet());
        workerIds.addAll(defectsByWorker.keySet());

        return workerIds.stream().map(id -> workerRow(id, runsByWorker.getOrDefault(id, List.of()),
                defectsByWorker.getOrDefault(id, List.of()))).toList();
    }

    private static WorkerStatisticsRow workerRow(Long id, List<StageRun> runs, List<AttributedDefects> defects) {
        var shared = Shared.of(runs, defects);
        return WorkerStatisticsRow.builder()
                .employeeId(id)
                .employeeCode(runs.isEmpty() ? defects.get(0).employeeCode() : runs.get(0).employeeCode())
                .name(runs.isEmpty() ? defects.get(0).fullName() : runs.get(0).fullName())
                .output((int) shared.output())
                .originalQty((int) shared.original())
                .reworkQty((int) shared.rework())
                .remakeQty((int) shared.remake())
                .ngQty((int) shared.ngQty())
                .attributedDefects((int) shared.attributedDefects())
                .defectRate(shared.output() > 0 ? (double) shared.attributedDefects() / shared.output() : null)
                .avgMinutesPerLens(averageMinutes(runs))
                .fastFlagCount((int) shared.fastFinishes())
                .build();
    }

    /** Average minutes of a finished stage record (the screen labels it "per run"), null without one. */
    private static Double averageMinutes(List<StageRun> runs) {
        var minutes = runs.stream().filter(WorkerOutputRules::finished)
                .filter(run -> run.startedAt() != null && run.completedAt() != null)
                .mapToLong(WorkerOutputRules::minutes).summaryStatistics();
        return minutes.getCount() == 0 ? null : (double) minutes.getSum() / minutes.getCount();
    }
}
