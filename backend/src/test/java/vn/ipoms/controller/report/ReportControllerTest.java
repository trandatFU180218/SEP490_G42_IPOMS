package vn.ipoms.controller.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsRow;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportControllerTest {

    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private DefectReportRepository defectReportRepository;

    @InjectMocks
    private ReportController reportController;

    @Test
    @DisplayName("getWorkerStatistics excludes admin/Lab Leader and counts fast-finished executions")
    void getWorkerStatistics_ExcludesNonWorkersAndCountsFastFinishes() {
        Employee admin = Employee.builder()
                .id(1L).employeeCode("admin").fullName("System Administrator")
                .department("IT").position("Administrator").build();
        Employee labLeader = Employee.builder()
                .id(6L).employeeCode("lablead").fullName("Lab Leader")
                .department("PRODUCTION").position("Lab Leader").build();
        Employee worker = Employee.builder()
                .id(8L).employeeCode("worker").fullName("Phạm Văn Thợ")
                .department("PRODUCTION").position("Technician").build();

        ProductionStage stagePrep = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        ProductionStage stageSurface = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();

        LocalDateTime now = LocalDateTime.now();
        // Historical fast execution where isFlagged was false (1 min vs 15 min standard -> < 7 min)
        StageExecution fastHistorical = StageExecution.builder()
                .id(10L).stage(stagePrep).worker(worker).status(StageExecutionStatus.FINISHED)
                .startedAt(now.minusMinutes(10)).completedAt(now.minusMinutes(9))
                .ngQty(0).flagged(false).build();
        // Normal duration execution (20 min vs 30 min standard -> >= 15 min)
        StageExecution normalExec = StageExecution.builder()
                .id(11L).stage(stageSurface).worker(worker).status(StageExecutionStatus.FINISHED)
                .startedAt(now.minusMinutes(25)).completedAt(now.minusMinutes(5))
                .ngQty(0).flagged(false).build();
        // Legacy seed execution assigned to admin
        StageExecution adminExec = StageExecution.builder()
                .id(12L).stage(stagePrep).worker(admin).status(StageExecutionStatus.FINISHED)
                .startedAt(now.minusMinutes(30)).completedAt(now.minusMinutes(15))
                .ngQty(0).flagged(false).build();
        // Execution assigned to labLeader
        StageExecution leadExec = StageExecution.builder()
                .id(13L).stage(stagePrep).worker(labLeader).status(StageExecutionStatus.FINISHED)
                .startedAt(now.minusMinutes(30)).completedAt(now.minusMinutes(15))
                .ngQty(0).flagged(false).build();

        when(stageExecutionRepository.findByCompletedAtGreaterThanEqualAndCompletedAtLessThan(any(), any()))
                .thenReturn(List.of(fastHistorical, normalExec, adminExec, leadExec));
        when(productionStageRepository.findAllByOrderByStageNoAsc())
                .thenReturn(List.of(stagePrep, stageSurface));
        when(employeeRepository.findAll())
                .thenReturn(List.of(admin, labLeader, worker));
        when(defectReportRepository.findByResponsibleWorkerId(8L))
                .thenReturn(List.of());

        ApiResponse<WorkerStatisticsResponse> response = reportController.getWorkerStatistics(
                LocalDate.now().minusDays(7), LocalDate.now());

        WorkerStatisticsResponse data = response.getData();
        assertThat(data.getWorkers()).hasSize(1);
        WorkerStatisticsRow row = data.getWorkers().get(0);
        assertThat(row.getEmployeeCode()).isEqualTo("worker");
        assertThat(row.getOutput()).isEqualTo(2);
        assertThat(row.getFastFlagCount()).isEqualTo(1);
        assertThat(data.getTotalOutput()).isEqualTo(2);
    }
}
