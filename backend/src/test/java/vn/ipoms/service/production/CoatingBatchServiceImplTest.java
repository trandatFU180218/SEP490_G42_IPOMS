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
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.CoatingBatchRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.common.CodeGeneratorService;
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
    private ProductionStageRepository productionStageRepository;
    @Mock
    private WorkerStationService workerStationService;
    @Mock
    private CodeGeneratorService codeGeneratorService;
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
    @DisplayName("Thêm JOB vào mẻ bị từ chối khi cổng trạm không cho phép bắt đầu")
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
    @DisplayName("JOB thuộc công đoạn khác không thể tham gia mẻ phủ")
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
    @DisplayName("Hoàn thành mẻ sẽ kết thúc từng JOB đang chạy qua trạm và đẩy sang chờ QC")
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

    @Test
    @DisplayName("UTC001 createBatch: công đoạn và thợ hợp lệ tạo mẻ phủ kèm mã sinh tự động")
    void createBatch_Success() {
        Employee worker = Employee.builder().id(1L).fullName("Worker 1").build();
        ProductionStage arStage = ProductionStage.builder().id(4L).stageNo(4).name("AR Coat").build();
        when(productionStageRepository.findById(4L)).thenReturn(Optional.of(arStage));
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(worker));
        when(codeGeneratorService.generateCoatingBatchCode("AR")).thenReturn("AR-261123-01");
        when(coatingBatchRepository.save(any(CoatingBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        CoatingBatch created = coatingBatchService.createBatch("AR", 4L, 1L);

        assertThat(created.getBatchCode()).isEqualTo("AR-261123-01");
        assertThat(created.getStage()).isSameAs(arStage);
        assertThat(created.getWorker()).isSameAs(worker);
        assertThat(created.getStartedAt()).isNotNull();
    }

    @Test
    @DisplayName("UTC002 createBatch: không tìm thấy công đoạn ném ResourceNotFoundException")
    void createBatch_StageNotFound_ThrowsResourceNotFound() {
        when(productionStageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> coatingBatchService.createBatch("AR", 99L, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(coatingBatchRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC008 createBatch: không tìm thấy thợ ném ResourceNotFoundException")
    void createBatch_WorkerNotFound_ThrowsResourceNotFound() {
        when(productionStageRepository.findById(4L)).thenReturn(Optional.of(hardCoat));
        when(employeeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> coatingBatchService.createBatch("AR", 4L, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(coatingBatchRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC003 addExecutionToBatch: mẻ đang mở khớp công đoạn bắt đầu và gán lượt chạy")
    void addExecutionToBatch_Success_WithUserLinkedWorker() {
        batch.setWorker(Employee.builder().id(101L).user(User.builder().id(501L).build()).build());
        StageExecution exec = execution(21L, hardCoat, StageExecutionStatus.NOT_STARTED);
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(stageExecutionRepository.findById(21L)).thenReturn(Optional.of(exec));
        when(workerStationService.scanStartStage(21L, 501L)).thenReturn(exec);
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution saved = coatingBatchService.addExecutionToBatch(7L, 21L);

        assertThat(saved.getCoatingBatch()).isSameAs(batch);
        assertThat(saved.getStartedAt()).isEqualTo(batch.getStartedAt());
    }

    @Test
    @DisplayName("UTC004 addExecutionToBatch: mẻ đã hoàn thành ném BAD_REQUEST")
    void addExecutionToBatch_CompletedBatch_ThrowsBadRequest() {
        batch.setCompletedAt(LocalDateTime.now().minusMinutes(5));
        StageExecution exec = execution(21L, hardCoat, StageExecutionStatus.NOT_STARTED);
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(stageExecutionRepository.findById(21L)).thenReturn(Optional.of(exec));

        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 21L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC009 addExecutionToBatch: từ chối khi thiếu mẻ, thiếu lượt chạy hoặc stage bị null")
    void addExecutionToBatch_NotFoundAndNullStage() {
        when(coatingBatchRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(999L, 21L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 999L))
                .isInstanceOf(ResourceNotFoundException.class);

        StageExecution nullStageExec = execution(22L, null, StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findById(22L)).thenReturn(Optional.of(nullStageExec));
        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 22L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);

        batch.setStage(null);
        StageExecution validExec = execution(23L, hardCoat, StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findById(23L)).thenReturn(Optional.of(validExec));
        assertThatThrownBy(() -> coatingBatchService.addExecutionToBatch(7L, 23L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC006 completeBatch: mẻ đã hoàn thành trước đó ném BAD_REQUEST")
    void completeBatch_AlreadyCompleted_ThrowsBadRequest() {
        batch.setCompletedAt(LocalDateTime.now().minusMinutes(5));
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));

        assertThatThrownBy(() -> coatingBatchService.completeBatch(7L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC007 completeBatch: mẻ không có lượt chạy nào vẫn hoàn thành sạch sẽ")
    void completeBatch_EmptyExecutions_CompletesCleanly() {
        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(employeeRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(employeeRepository.findById(101L)).thenReturn(Optional.of(batch.getWorker()));
        when(coatingBatchRepository.save(any(CoatingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stageExecutionRepository.findByCoatingBatchId(7L)).thenReturn(List.of());

        CoatingBatch result = coatingBatchService.completeBatch(7L, 101L);

        assertThat(result.getCompletedAt()).isNotNull();
        verify(workerStationService, never()).scanFinishStage(any(), any());
    }

    @Test
    @DisplayName("UTC010 completeBatch: mẻ hoặc người hoàn thành không tồn tại ném ResourceNotFoundException")
    void completeBatch_NotFound_ThrowsResourceNotFound() {
        when(coatingBatchRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> coatingBatchService.completeBatch(999L, 101L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(coatingBatchRepository.findById(7L)).thenReturn(Optional.of(batch));
        when(employeeRepository.findByUserId(999L)).thenReturn(Optional.empty());
        when(employeeRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> coatingBatchService.completeBatch(7L, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTC012 listBatches: trả về danh sách mẻ phủ có phân trang")
    void listBatches_ReturnsPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<CoatingBatch> expected = new PageImpl<>(List.of(batch), pageable, 1);
        when(coatingBatchRepository.findAll(pageable)).thenReturn(expected);

        Page<CoatingBatch> result = coatingBatchService.listBatches(pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).containsExactly(batch);
    }

    @Test
    @DisplayName("UTC013 getBatchExecutions: trả về danh sách lượt chạy thuộc mẻ phủ")
    void getBatchExecutions_ReturnsList() {
        StageExecution exec = execution(21L, hardCoat, StageExecutionStatus.IN_PROCESS);
        when(stageExecutionRepository.findByCoatingBatchId(7L)).thenReturn(List.of(exec));

        List<StageExecution> result = coatingBatchService.getBatchExecutions(7L);

        assertThat(result).containsExactly(exec);
    }
}
