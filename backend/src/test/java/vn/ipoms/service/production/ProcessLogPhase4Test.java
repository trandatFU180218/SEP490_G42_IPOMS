package vn.ipoms.service.production;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import vn.ipoms.controller.production.ProcessLogController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.impl.ProcessLogServiceImpl;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessLogPhase4Test {

    @Mock
    private StageExecutionRepository stageExecutionRepository;

    @Mock
    private JobLensRepository jobLensRepository;

    @InjectMocks
    private ProcessLogServiceImpl processLogService;

    private ProcessLogController processLogController;

    private ProductionJob job;
    private ProductionStage stage2;
    private Employee worker;
    private StageExecution execFinished;
    private StageExecution execStopped;

    @BeforeEach
    void setUp() {
        processLogController = new ProcessLogController(processLogService);
        RxOrder order = RxOrder.builder().id(100L).orderCode("ORD-100").build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).build();
        job = ProductionJob.builder().id(300L).jobNo("JOB-300").orderItem(item).build();

        JobLens lensR = JobLens.builder().id(401L).productionJob(job).orderEye(OrderEye.builder().side(EyeSide.R).build()).lensStatus(LensStatus.IN_PRODUCTION).build();
        JobLens lensL = JobLens.builder().id(402L).productionJob(job).orderEye(OrderEye.builder().side(EyeSide.L).build()).lensStatus(LensStatus.IN_PRODUCTION).build();
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));

        stage2 = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        worker = Employee.builder().id(50L).fullName("Worker Nguyen").build();

        // Stored at completion: standard 30 min in force then, 10 min run -> flagged. The log reads these values only.
        execFinished = StageExecution.builder()
                .id(1L)
                .productionJob(job)
                .stage(stage2)
                .worker(worker)
                .seq(2)
                .status(StageExecutionStatus.FINISHED)
                .startedAt(LocalDateTime.of(2026, 11, 18, 10, 0))
                .completedAt(LocalDateTime.of(2026, 11, 18, 10, 10))
                .rework(false)
                .flagged(true)
                .stdMinutesApplied(30)
                .build();

        // execStopped: stopped after defect report with ngQty = 1
        execStopped = StageExecution.builder()
                .id(2L)
                .productionJob(job)
                .stage(stage2)
                .worker(worker)
                .seq(2)
                .status(StageExecutionStatus.STOPPED)
                .startedAt(LocalDateTime.of(2026, 11, 18, 11, 0))
                .completedAt(LocalDateTime.of(2026, 11, 18, 11, 20))
                .stopReason("Trầy xước bề mặt")
                .ngQty(1)
                .rework(true)
                .build();
    }

    @Test
    @DisplayName("ProcessLog: calculates dynamic okQty and ngQty for finished and stopped executions")
    void testProcessLogQuantitiesAndFields() {
        when(stageExecutionRepository.findAll()).thenReturn(List.of(execFinished, execStopped));

        ApiResponse<Page<ProcessLogResponse>> res = processLogController.getProcessLogs(
                null, null, null, null, null, PageRequest.of(0, 10));

        assertThat(res.getData()).isNotNull();
        List<ProcessLogResponse> content = res.getData().getContent();
        assertThat(content).hasSize(2);

        // Sort is newest first -> execStopped (11:20) should come before execFinished (10:10)
        ProcessLogResponse first = content.get(0);
        assertThat(first.getId()).isEqualTo(2L);
        assertThat(first.getStatus()).isEqualTo("STOPPED");
        assertThat(first.getStopReason()).isEqualTo("Trầy xước bề mặt");
        assertThat(first.isRework()).isTrue();
        assertThat(first.getOkQty()).isEqualTo(0);
        assertThat(first.getNgQty()).isEqualTo(1);

        ProcessLogResponse second = content.get(1);
        assertThat(second.getId()).isEqualTo(1L);
        assertThat(second.getStatus()).isEqualTo("FINISHED");
        assertThat(second.isFastFlag()).isTrue();
        assertThat(second.getStandardMinutes()).isEqualTo(30);
        assertThat(second.getOkQty()).isEqualTo(2);
        assertThat(second.getNgQty()).isEqualTo(0);
    }

    @Test
    @DisplayName("ProcessLog: fastOnly filter returns only executions faster than half standard time")
    void testFastOnlyFilter() {
        when(stageExecutionRepository.findAll()).thenReturn(List.of(execFinished, execStopped));

        ApiResponse<Page<ProcessLogResponse>> res = processLogController.getProcessLogs(
                true, null, null, null, null, PageRequest.of(0, 10));

        assertThat(res.getData()).isNotNull();
        List<ProcessLogResponse> content = res.getData().getContent();
        assertThat(content).hasSize(1);
        assertThat(content.get(0).getId()).isEqualTo(1L);
        assertThat(content.get(0).isFastFlag()).isTrue();
    }

    @Test
    @DisplayName("ProcessLog: date range filters by completedAt date")
    void testDateRangeFilter() {
        when(stageExecutionRepository.findAll()).thenReturn(List.of(execFinished, execStopped));

        // When filtering for a different date, returns empty
        ApiResponse<Page<ProcessLogResponse>> res = processLogController.getProcessLogs(
                null, null, null, "2026-11-19", "2026-11-19", PageRequest.of(0, 10));

        assertThat(res.getData().getContent()).isEmpty();

        // When filtering matching date, returns results
        ApiResponse<Page<ProcessLogResponse>> resMatch = processLogController.getProcessLogs(
                null, null, null, "2026-11-18", "2026-11-18", PageRequest.of(0, 10));

        assertThat(resMatch.getData().getContent()).hasSize(2);
    }

    @Test
    @DisplayName("T6: the log shows the flag and standard stored at completion, never recomputed from SC-18")
    void logReadsStoredFlagAndStandard() {
        // Completed in 1 minute when the stage had no standard minutes: not flagged, standard 0. A later SC-18 edit
        // (no repository is consulted here) cannot turn it into a fast run.
        StageExecution quickRun = StageExecution.builder()
                .id(3L).productionJob(job).stage(stage2).worker(worker).seq(2)
                .status(StageExecutionStatus.FINISHED)
                .startedAt(LocalDateTime.of(2026, 11, 19, 9, 0))
                .completedAt(LocalDateTime.of(2026, 11, 19, 9, 1))
                .flagged(false).stdMinutesApplied(0)
                .build();
        when(stageExecutionRepository.findAll()).thenReturn(List.of(quickRun));

        ProcessLogResponse log = processLogController.getProcessLogs(null, null, null, null, null, PageRequest.of(0, 10))
                .getData().getContent().get(0);

        assertThat(log.isFastFlag()).isFalse();
        assertThat(log.getStandardMinutes()).isZero();
    }
}
