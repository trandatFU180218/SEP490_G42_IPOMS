package vn.ipoms.service.production;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.CoatingBatchRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.impl.CoatingBatchServiceImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A coating batch must go through the same station gates as a single JOB scan (GBR-QC-03, GBR-QC-05). */
@ExtendWith(MockitoExtension.class)
class CoatingBatchServiceImplTest {

    @Mock
    private CoatingBatchRepository coatingBatchRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private WorkerStationService workerStationService;
    @Mock
    private EmployeeRepository employeeRepository;

    @InjectMocks
    private CoatingBatchServiceImpl coatingBatchService;

    private ProductionStage hardCoat;
    private CoatingBatch batch;

    @BeforeEach
    void setUp() {
        hardCoat = ProductionStage.builder().id(3L).stageNo(3).name("Hard Coat").build();
        batch = CoatingBatch.builder().id(7L).stage(hardCoat)
                .worker(Employee.builder().id(101L).build())
                .startedAt(LocalDateTime.now().minusMinutes(30)).build();
    }

    private StageExecution execution(long id, ProductionStage stage, StageExecutionStatus status) {
        return StageExecution.builder().id(id).stage(stage).status(status).build();
    }

    @Test
    @DisplayName("Adding a JOB to a batch is rejected when the station gate rejects its start")
    void addingJobUsesStationStartGate() {
        StageExecution exec = execution(21L, hardCoat, StageExecutionStatus.NOT_STARTED);
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(stageExecutionRepository.findById(21L)).thenReturn(Optional.of(exec));
        when(workerStationService.scanStartStage(21L, 101L))
                .thenThrow(new AppException(ErrorCode.BAD_REQUEST, "QC1 not passed"));

        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 21L))
                .isInstanceOf(AppException.class);
        assertThat(exec.getCoatingBatch()).isNull();
        verify(stageExecutionRepository, never()).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("A JOB of another stage cannot join the batch")
    void addingJobOfOtherStageIsRejected() {
        StageExecution exec = execution(22L, ProductionStage.builder().id(4L).stageNo(4).build(),
                StageExecutionStatus.NOT_STARTED);
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(stageExecutionRepository.findById(22L)).thenReturn(Optional.of(exec));

        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 22L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
        verify(workerStationService, never()).scanStartStage(any(), any());
    }

    @Test
    @DisplayName("Completing a batch finishes each running JOB through the station, which queues QC")
    void completingBatchFinishesThroughStation() {
        StageExecution running = execution(21L, hardCoat, StageExecutionStatus.IN_PROCESS);
        StageExecution alreadyFinished = execution(23L, hardCoat, StageExecutionStatus.FINISHED);
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(coatingBatchRepository.save(any(CoatingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stageExecutionRepository.findByCoatingBatchId(7L)).thenReturn(List.of(running, alreadyFinished));

        coatingBatchService.completeBatch(7L, null);

        verify(workerStationService).scanFinishStage(21L, 101L);
        verify(workerStationService, never()).scanFinishStage(23L, 101L);
        assertThat(batch.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("UTC_PROD_011 [Abnormal]: Thợ khác hoàn thành mẻ phủ bị từ chối, mẻ giữ nguyên")
    void anotherWorkerCannotCompleteTheBatch() {
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(employeeRepository.findByUserId(22L)).thenReturn(Optional.of(Employee.builder().id(202L).build()));

        assertThatThrownBy(() -> coatingBatchService.completeBatch(7L, 22L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);

        assertThat(batch.getCompletedAt()).isNull();
        verify(coatingBatchRepository, never()).save(any());
        verify(workerStationService, never()).scanFinishStage(any(), any());
    }

    @Test
    @DisplayName("UTC_PROD_012 [Normal]: Thợ đã bắt đầu mẻ hoàn thành mẻ thành công")
    void workerWhoStartedCompletesTheBatch() {
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(coatingBatchRepository.save(any(CoatingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(employeeRepository.findByUserId(11L)).thenReturn(Optional.of(batch.getWorker()));
        when(stageExecutionRepository.findByCoatingBatchId(7L))
                .thenReturn(List.of(execution(21L, hardCoat, StageExecutionStatus.IN_PROCESS)));

        coatingBatchService.completeBatch(7L, 11L);

        assertThat(batch.getCompletedAt()).isNotNull();
        verify(workerStationService).scanFinishStage(21L, 11L);
    }
}
