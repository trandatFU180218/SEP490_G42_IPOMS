package vn.ipoms.service.production;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.ipoms.controller.production.ProcessLogController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.impl.ProcessLogServiceImpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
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
    @DisplayName("ProcessLog: calculates dynamic okQty and ngQty using batch lens counts")
    void testProcessLogQuantitiesAndFields() {
        when(stageExecutionRepository.searchProcessLogs(eq(false), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(execStopped, execFinished)));
        when(jobLensRepository.countByProductionJobIdIn(any()))
                .thenReturn(Collections.singletonList(new Object[]{300L, 2L}));

        ApiResponse<Page<ProcessLogResponse>> res = processLogController.getProcessLogs(
                null, null, null, null, null, PageRequest.of(0, 10));

        assertThat(res.getData()).isNotNull();
        List<ProcessLogResponse> content = res.getData().getContent();
        assertThat(content).hasSize(2);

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
    @DisplayName("ProcessLog: fastOnly filter delegates to DB query")
    void testFastOnlyFilter() {
        when(stageExecutionRepository.searchProcessLogs(eq(true), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(execFinished)));
        when(jobLensRepository.countByProductionJobIdIn(any()))
                .thenReturn(Collections.singletonList(new Object[]{300L, 2L}));

        ApiResponse<Page<ProcessLogResponse>> res = processLogController.getProcessLogs(
                true, null, null, null, null, PageRequest.of(0, 10));

        assertThat(res.getData().getContent()).hasSize(1);
        assertThat(res.getData().getContent().get(0).getId()).isEqualTo(1L);
        assertThat(res.getData().getContent().get(0).isFastFlag()).isTrue();
    }

    @Test
    @DisplayName("ProcessLog: date range converts from/to into inclusive [start, nextDayStart) DB bounds")
    void testDateRangeFilter() {
        LocalDateTime expectedFrom = LocalDateTime.of(2026, 11, 18, 0, 0);
        LocalDateTime expectedToExclusive = LocalDateTime.of(2026, 11, 19, 0, 0);
        when(stageExecutionRepository.searchProcessLogs(
                anyBoolean(), isNull(), isNull(), eq(expectedFrom), eq(expectedToExclusive), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(execStopped, execFinished)));
        when(jobLensRepository.countByProductionJobIdIn(any()))
                .thenReturn(Collections.singletonList(new Object[]{300L, 2L}));

        ApiResponse<Page<ProcessLogResponse>> resMatch = processLogController.getProcessLogs(
                null, null, null, LocalDate.of(2026, 11, 18), LocalDate.of(2026, 11, 18), PageRequest.of(0, 10));

        assertThat(resMatch.getData().getContent()).hasSize(2);
        verify(stageExecutionRepository).searchProcessLogs(
                eq(false), isNull(), isNull(), eq(expectedFrom), eq(expectedToExclusive), any(Pageable.class));
    }

    @Test
    @DisplayName("T6: the log shows the flag and standard stored at completion, never recomputed from SC-18")
    void logReadsStoredFlagAndStandard() {
        StageExecution quickRun = StageExecution.builder()
                .id(3L).productionJob(job).stage(stage2).worker(worker).seq(2)
                .status(StageExecutionStatus.FINISHED)
                .startedAt(LocalDateTime.of(2026, 11, 19, 9, 0))
                .completedAt(LocalDateTime.of(2026, 11, 19, 9, 1))
                .flagged(false).stdMinutesApplied(0)
                .build();
        when(stageExecutionRepository.searchProcessLogs(eq(false), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(quickRun)));
        when(jobLensRepository.countByProductionJobIdIn(any()))
                .thenReturn(Collections.singletonList(new Object[]{300L, 2L}));

        ProcessLogResponse log = processLogController.getProcessLogs(null, null, null, null, null, PageRequest.of(0, 10))
                .getData().getContent().get(0);

        assertThat(log.isFastFlag()).isFalse();
        assertThat(log.getStandardMinutes()).isZero();
    }
}
