package vn.ipoms.service.production.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UC-LL-06 View process log: one row per stage run with its time, quantities and the fast flag stored at completion
 * (SC-18). Lens counts are read in one batch query for the page.
 */
@ExtendWith(MockitoExtension.class)
class ProcessLogServiceImplTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 29, 10, 0);

    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private JobLensRepository jobLensRepository;

    @InjectMocks
    private ProcessLogServiceImpl service;

    private ProductionJob job;
    private ProductionStage surface;
    private Employee worker;

    @BeforeEach
    void setUp() {
        RxOrder order = RxOrder.builder().id(100L).orderCode("RX-2612-0001").build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).build();
        job = ProductionJob.builder().id(300L).jobNo("J-2612-001").orderItem(item).build();
        surface = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        worker = Employee.builder().id(50L).fullName("Worker Nguyen").build();
    }

    private StageExecution.StageExecutionBuilder run(long id, StageExecutionStatus status) {
        return StageExecution.builder().id(id).productionJob(job).stage(surface).worker(worker).seq(2).eye("BOTH")
                .status(status).startedAt(START);
    }

    private void givenRows(StageExecution... rows) {
        when(stageExecutionRepository.searchProcessLogs(anyBoolean(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(Arrays.asList(rows), PAGE, rows.length));
    }

    private void givenLensCounts(Object[]... rows) {
        when(jobLensRepository.countByProductionJobIdIn(any())).thenReturn(new ArrayList<>(Arrays.asList(rows)));
    }

    private ProcessLogResponse only(Page<ProcessLogResponse> page) {
        assertThat(page.getContent()).hasSize(1);
        return page.getContent().get(0);
    }

    @Test
    @DisplayName("UTC001 getProcessLogs: no filter and no run returns an empty page")
    void utc001NoFilterEmptyPage() {
        when(stageExecutionRepository.searchProcessLogs(anyBoolean(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PAGE, 0));

        Page<ProcessLogResponse> page = service.getProcessLogs(null, null, null, null, null, PAGE);

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
        verify(stageExecutionRepository).searchProcessLogs(eq(false), isNull(), isNull(), isNull(), isNull(),
                any());
        verify(jobLensRepository, never()).countByProductionJobIdIn(any());
    }

    @Test
    @DisplayName("UTC002 getProcessLogs: the date range covers the whole last day")
    void utc002FiltersAndDateRange() {
        when(stageExecutionRepository.searchProcessLogs(anyBoolean(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PAGE, 0));

        service.getProcessLogs(true, 50L, 300L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 29), PAGE);

        verify(stageExecutionRepository).searchProcessLogs(eq(true), eq(50L), eq(300L),
                eq(LocalDateTime.of(2026, 12, 1, 0, 0)), eq(LocalDateTime.of(2026, 12, 30, 0, 0)), any());
    }

    @Test
    @DisplayName("UTC003 getProcessLogs: a fast finished run of both eyes")
    void utc003FastFinishedRun() {
        givenRows(run(1L, StageExecutionStatus.FINISHED).completedAt(START.plusMinutes(10)).flagged(true)
                .stdMinutesApplied(30).build());
        givenLensCounts(new Object[] {300L, 2L});

        ProcessLogResponse row = only(service.getProcessLogs(false, null, null, null, null, PAGE));

        assertThat(row.getId()).isEqualTo(1L);
        assertThat(row.getJobId()).isEqualTo(300L);
        assertThat(row.getJobNumber()).isEqualTo("J-2612-001");
        assertThat(row.getOrderCode()).isEqualTo("RX-2612-0001");
        assertThat(row.getStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(row.getStage().getStageNo()).isEqualTo(2);
        assertThat(row.getStage().getSeqNo()).isEqualTo(2);
        assertThat(row.getWorker().getEmployeeId()).isEqualTo(50L);
        assertThat(row.getWorker().getName()).isEqualTo("Worker Nguyen");
        assertThat(row.getDurationMinutes()).isEqualTo(10L);
        assertThat(row.getStandardMinutes()).isEqualTo(30);
        assertThat(row.getOkQty()).isEqualTo(2);
        assertThat(row.getNgQty()).isZero();
        assertThat(row.isFastFlag()).isTrue();
        assertThat(row.isRework()).isFalse();
        assertThat(row.getStatus()).isEqualTo("FINISHED");
        assertThat(row.getMachine()).isNull();
    }

    @Test
    @DisplayName("UTC004 getProcessLogs: a stopped one-eye rework run without NG quantity counts 1 NG")
    void utc004StoppedOneEyeRun() {
        givenRows(run(2L, StageExecutionStatus.STOPPED).eye("R").completedAt(START.plusMinutes(20)).ngQty(0)
                .rework(true).stopReason("Scratch").build());
        givenLensCounts(new Object[] {300L, 2L});

        ProcessLogResponse row = only(service.getProcessLogs(null, null, null, null, null, PAGE));

        assertThat(row.getEye()).isEqualTo("R");
        assertThat(row.getOkQty()).isZero();
        assertThat(row.getNgQty()).isEqualTo(1);
        assertThat(row.isFastFlag()).isFalse();
        assertThat(row.isRework()).isTrue();
        assertThat(row.getStopReason()).isEqualTo("Scratch");
        assertThat(row.getStatus()).isEqualTo("STOPPED");
    }

    @Test
    @DisplayName("UTC005 getProcessLogs: the stored NG quantity is shown as is")
    void utc005StoredNgQuantity() {
        givenRows(run(3L, StageExecutionStatus.STOPPED).completedAt(START.plusMinutes(5)).ngQty(2).build());
        givenLensCounts(new Object[] {300L, 2L});

        assertThat(only(service.getProcessLogs(null, null, null, null, null, PAGE)).getNgQty()).isEqualTo(2);
    }

    @Test
    @DisplayName("UTC006 getProcessLogs: a running run has no duration and no quantities; "
            + "a flag on an unfinished run is not shown")
    void utc006RunningRun() {
        givenRows(run(4L, StageExecutionStatus.IN_PROCESS).flagged(true).ngQty(null).build());
        givenLensCounts(new Object[] {300L, 2L});

        ProcessLogResponse row = only(service.getProcessLogs(null, null, null, null, null, PAGE));

        assertThat(row.getDurationMinutes()).isZero();
        assertThat(row.getFinishedAt()).isNull();
        assertThat(row.getOkQty()).isZero();
        assertThat(row.getNgQty()).isZero();
        assertThat(row.isFastFlag()).isFalse();
        assertThat(row.getStandardMinutes()).isNull();
    }

    @Test
    @DisplayName("UTC007 getProcessLogs: a run without JOB, stage, worker, start time or status")
    void utc007RunWithoutRelations() {
        givenRows(StageExecution.builder().id(5L).productionJob(null).stage(null).worker(null).status(null)
                .completedAt(START).build());

        ProcessLogResponse row = only(service.getProcessLogs(null, null, null, null, null, PAGE));

        assertThat(row.getJobId()).isNull();
        assertThat(row.getJobNumber()).isNull();
        assertThat(row.getOrderCode()).isNull();
        assertThat(row.getStage()).isNull();
        assertThat(row.getWorker()).isNull();
        assertThat(row.getStatus()).isNull();
        assertThat(row.getDurationMinutes()).isZero();
        assertThat(row.getOkQty()).isZero();
        verify(jobLensRepository, never()).countByProductionJobIdIn(any());
    }

    @Test
    @DisplayName("UTC008 getProcessLogs: a JOB without lens count, with 0 or an empty count, is counted as 2 lenses")
    void utc008LensCountFallsBackToTwo() {
        ProductionJob noItem = ProductionJob.builder().id(301L).jobNo("J-2612-002").build();
        ProductionJob noOrder = ProductionJob.builder().id(302L).jobNo("J-2612-003")
                .orderItem(OrderItem.builder().id(201L).build()).build();
        ProductionJob notCounted = ProductionJob.builder().id(303L).jobNo("J-2612-004").build();
        ProductionJob unsaved = ProductionJob.builder().id(null).jobNo("J-NEW").build();
        StageExecution first = run(6L, StageExecutionStatus.FINISHED).productionJob(noItem)
                .completedAt(START.plusMinutes(10)).build();
        StageExecution second = run(7L, StageExecutionStatus.FINISHED).productionJob(noOrder)
                .completedAt(START.plusMinutes(10)).build();
        StageExecution third = run(8L, StageExecutionStatus.FINISHED).productionJob(notCounted)
                .completedAt(START.plusMinutes(10)).build();
        StageExecution fourth = run(9L, StageExecutionStatus.FINISHED).productionJob(unsaved)
                .completedAt(START.plusMinutes(10)).build();
        givenRows(first, second, third, fourth);
        givenLensCounts(new Object[] {301L, 0L}, new Object[] {302L, null});

        List<ProcessLogResponse> rows = service.getProcessLogs(null, null, null, null, null, PAGE).getContent();

        assertThat(rows).extracting(ProcessLogResponse::getOkQty).containsExactly(2, 2, 2, 2);
        assertThat(rows).extracting(ProcessLogResponse::getOrderCode).containsOnlyNulls();
        assertThat(rows.get(3).getJobId()).isNull();
        assertThat(rows.get(3).getJobNumber()).isEqualTo("J-NEW");
    }

    @Test
    @DisplayName("UTC009 getProcessLogs: a JOB with one lens counts 1 OK for a both-eye run")
    void utc009OneLensJob() {
        givenRows(run(10L, StageExecutionStatus.FINISHED).completedAt(START.plusMinutes(10)).build());
        givenLensCounts(new Object[] {300L, 1L});

        assertThat(only(service.getProcessLogs(null, null, null, null, null, PAGE)).getOkQty()).isEqualTo(1);
    }
}
