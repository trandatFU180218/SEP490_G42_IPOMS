package vn.ipoms.controller.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.dto.response.report.StageStatisticsRow;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsRow;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.util.AppConstants;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping(AppConstants.API_V1 + "/reports")
@RequiredArgsConstructor
public class ReportController {

    private final StageExecutionRepository stageExecutionRepository;
    private final ProductionStageRepository productionStageRepository;
    private final EmployeeRepository employeeRepository;
    private final DefectReportRepository defectReportRepository;

    @GetMapping("/worker-statistics")
    public ApiResponse<WorkerStatisticsResponse> getWorkerStatistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        LocalDate fromDate = from != null ? from : LocalDate.now().minusDays(30);
        LocalDate toDate = to != null ? to : LocalDate.now();
        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.plusDays(1).atStartOfDay();

        List<StageExecution> executions = stageExecutionRepository
                .findByCompletedAtGreaterThanEqualAndCompletedAtLessThan(start, end);
        List<ProductionStage> stages = productionStageRepository.findAllByOrderByStageNoAsc();
        List<Employee> employees = employeeRepository.findAll();

        Map<Long, Integer> stageOutput = new HashMap<>();
        Map<Long, Integer> stageNg = new HashMap<>();

        Map<Long, Integer> workerOk = new HashMap<>();
        Map<Long, Integer> workerNg = new HashMap<>();
        Map<Long, Integer> workerFast = new HashMap<>();
        Map<Long, Long> workerTotalMinutes = new HashMap<>();
        Map<Long, Integer> workerStageCount = new HashMap<>();

        for (StageExecution exec : executions) {
            if (exec.getStage() != null) {
                Long stageId = exec.getStage().getId();
                stageOutput.put(stageId, stageOutput.getOrDefault(stageId, 0) + 1);
                if (exec.getNgQty() != null && exec.getNgQty() > 0) {
                    stageNg.put(stageId, stageNg.getOrDefault(stageId, 0) + exec.getNgQty());
                }
            }

            if (exec.getWorker() != null) {
                Long empId = exec.getWorker().getId();
                int ng = exec.getNgQty() != null ? exec.getNgQty() : 0;
                workerOk.put(empId, workerOk.getOrDefault(empId, 0) + (ng > 0 ? 0 : 1));
                if (ng > 0) {
                    workerNg.put(empId, workerNg.getOrDefault(empId, 0) + ng);
                }
                if (exec.isFlagged() || StageExecutionPolicy.isFastFinish(exec)) {
                    workerFast.put(empId, workerFast.getOrDefault(empId, 0) + 1);
                }
                if (exec.getStartedAt() != null && exec.getCompletedAt() != null) {
                    long mins = java.time.Duration.between(exec.getStartedAt(), exec.getCompletedAt()).toMinutes();
                    workerTotalMinutes.put(empId, workerTotalMinutes.getOrDefault(empId, 0L) + mins);
                    workerStageCount.put(empId, workerStageCount.getOrDefault(empId, 0) + 1);
                }
            }
        }

        List<StageStatisticsRow> stageRows = new ArrayList<>();
        for (ProductionStage st : stages) {
            stageRows.add(StageStatisticsRow.builder()
                    .stage(JobStageResponse.builder()
                            .id(st.getId())
                            .stageCode("STAGE_" + st.getStageNo())
                            .stageName(st.getName())
                            .seqNo(st.getStageNo())
                            .stageNo(st.getStageNo())
                            .build())
                    .output(stageOutput.getOrDefault(st.getId(), 0))
                    .ngQty(stageNg.getOrDefault(st.getId(), 0))
                    .build());
        }

        List<WorkerStatisticsRow> workerRows = new ArrayList<>();
        int totalOutput = 0;
        int totalNg = 0;
        int totalAttributed = 0;

        for (Employee emp : employees) {
            if (!StageExecutionPolicy.isProductionWorker(emp)) {
                continue;
            }
            Long empId = emp.getId();
            int ok = workerOk.getOrDefault(empId, 0);
            int ng = workerNg.getOrDefault(empId, 0);
            int out = ok + ng;
            if (out == 0) continue;

            int attributed = defectReportRepository.findByResponsibleWorkerId(empId).size();
            Double defectRate = out > 0 ? (double) attributed / out : null;
            Integer stageCount = workerStageCount.get(empId);
            Long totalMins = workerTotalMinutes.get(empId);
            Double avgMins = (stageCount != null && stageCount > 0 && totalMins != null) ? (double) totalMins / stageCount : null;

            totalOutput += out;
            totalNg += ng;
            totalAttributed += attributed;

            workerRows.add(WorkerStatisticsRow.builder()
                    .employeeId(empId)
                    .employeeCode(emp.getEmployeeCode())
                    .name(emp.getFullName())
                    .output(out)
                    .okQty(ok)
                    .ngQty(ng)
                    .attributedDefects(attributed)
                    .defectRate(defectRate)
                    .avgMinutesPerLens(avgMins)
                    .fastFlagCount(workerFast.getOrDefault(empId, 0))
                    .build());
        }

        WorkerStatisticsResponse response = WorkerStatisticsResponse.builder()
                .from(fromDate.toString())
                .to(toDate.toString())
                .totalOutput(totalOutput)
                .totalNg(totalNg)
                .totalAttributedDefects(totalAttributed)
                .avgMinutesPerLens(null)
                .stages(stageRows)
                .workers(workerRows)
                .build();

        return ApiResponse.ok(response);
    }
}
