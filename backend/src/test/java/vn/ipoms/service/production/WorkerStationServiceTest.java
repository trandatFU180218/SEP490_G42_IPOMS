package vn.ipoms.service.production;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.dto.response.production.StationJobLookupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.WorkerStationServiceImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkerStationServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private OrderStateMachineService orderStateMachineService;
    @Mock
    private vn.ipoms.repository.production.ProductionStepRepository productionStepRepository;

    @InjectMocks
    private WorkerStationServiceImpl workerStationService;

    private Employee sampleWorker;
    private StageExecution sampleExecution;
    private ProductionJob sampleJob;
    private ProductionStage sampleStage;

    @BeforeEach
    void setUp() {
        sampleWorker = Employee.builder()
                .id(101L)
                .employeeCode("NV-001")
                .fullName("Nguyen Van Thợ")
                .pinHash("$2a$10$hashedPinValue")
                .build();

        sampleStage = ProductionStage.builder()
                .id(1L)
                .stageNo(1)
                .name("Tạo bề mặt (Surfacing)")
                .build();

        sampleJob = ProductionJob.builder()
                .id(501L)
                .jobNo("JOB-2026-001")
                .build();

        sampleExecution = StageExecution.builder()
                .id(1001L)
                .productionJob(sampleJob)
                .stage(sampleStage)
                .status(StageExecutionStatus.NOT_STARTED)
                .build();
    }

    // --- authenticateStationWorker ---

    @Test
    @DisplayName("UTC_PROD_001 [Normal]: Xác thực mã PIN thợ thành công")
    void authenticateStationWorker_Success() {
        when(employeeRepository.findByEmployeeCode("NV-001")).thenReturn(Optional.of(sampleWorker));
        when(passwordEncoder.matches("1234", sampleWorker.getPinHash())).thenReturn(true);

        Employee result = workerStationService.authenticateStationWorker("NV-001", "1234");

        assertThat(result).isNotNull();
        assertThat(result.getEmployeeCode()).isEqualTo("NV-001");
        verify(employeeRepository).findByEmployeeCode("NV-001");
        verify(passwordEncoder).matches("1234", sampleWorker.getPinHash());
    }

    @Test
    @DisplayName("UTC_PROD_002 [Abnormal]: Xác thực thất bại khi sai mã PIN")
    void authenticateStationWorker_WrongPin_ThrowsException() {
        when(employeeRepository.findByEmployeeCode("NV-001")).thenReturn(Optional.of(sampleWorker));
        when(passwordEncoder.matches("9999", sampleWorker.getPinHash())).thenReturn(false);

        assertThatThrownBy(() -> workerStationService.authenticateStationWorker("NV-001", "9999"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("UTC_PROD_003 [Abnormal]: Xác thực thất bại khi không tìm thấy mã nhân viên")
    void authenticateStationWorker_NotFound_ThrowsException() {
        when(employeeRepository.findByEmployeeCode("NV-999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> workerStationService.authenticateStationWorker("NV-999", "1234"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_CREDENTIALS);
    }

    // --- scanStartStage ---

    @Test
    @DisplayName("UTC_PROD_004 [Normal]: Quét bắt đầu công đoạn thành công")
    void scanStartStage_Success() {
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(sampleJob.getId())).thenReturn(List.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of());
        when(employeeRepository.findByUserId(101L)).thenReturn(Optional.of(sampleWorker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution started = workerStationService.scanStartStage(1001L, 101L);

        assertThat(started.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
        assertThat(started.getWorker()).isEqualTo(sampleWorker);
        assertThat(started.getStartedAt()).isNotNull();
        verify(stageExecutionRepository).save(sampleExecution);
    }

    @Test
    @DisplayName("UTC_PROD_004B [Abnormal]: Quét bắt đầu bị chặn khi tròng đang ở trạng thái WAITING_QC1")
    void scanStartStage_BlockedWhenWaitingQc() {
        JobLens lens = JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(LensStatus.WAITING_QC1).build();
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(sampleJob.getId())).thenReturn(List.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of(lens));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST)
                .satisfies(ex -> assertThat(((AppException) ex).getArgs()[0].toString()).contains("chờ kiểm tra"));
    }

    @Test
    @DisplayName("UTC_PROD_004C [Abnormal]: Quét bắt đầu bị chặn khi tròng đang ở trạng thái lỗi FAIL_1")
    void scanStartStage_BlockedWhenLensInError() {
        JobLens lens = JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(LensStatus.FAIL_1).build();
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(sampleJob.getId())).thenReturn(List.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of(lens));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST)
                .satisfies(ex -> assertThat(((AppException) ex).getArgs()[0].toString()).contains("lỗi hoặc chờ xử lý"));
    }

    @Test
    @DisplayName("UTC_PROD_005 [Abnormal]: Quét bắt đầu thất bại khi công đoạn đã ở trạng thái IN_PROCESS")
    void scanStartStage_AlreadyInProcess_ThrowsBadRequest() {
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    // --- scanFinishStage ---

    @Test
    @DisplayName("UTC_PROD_006 [Normal]: Quét kết thúc công đoạn trung gian thành công")
    void scanFinishStage_IntermediateStage_Success() {
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 101L);

        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(finished.getCompletedAt()).isNotNull();
        verify(jobLensRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC_PROD_006B [Normal]: Quét kết thúc Công đoạn 2 (Surface) chuyển tròng sang WAITING_QC1")
    void scanFinishStage_Stage2Surface_TransitionsToWaitingQc1() {
        ProductionStage stageSurface = ProductionStage.builder().id(2L).stageNo(2).name("Tạo bề mặt").build();
        sampleExecution.setStage(stageSurface);
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);

        JobLens lensRight = JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(LensStatus.IN_PRODUCTION).build();
        JobLens lensLeft = JobLens.builder().id(12L).productionJob(sampleJob).lensStatus(LensStatus.IN_PRODUCTION).build();

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of(lensRight, lensLeft));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 101L);

        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(lensRight.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        assertThat(lensLeft.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        verify(jobLensRepository, times(2)).save(any(JobLens.class));
    }

    private List<JobLens> finishStage(int stageNo, List<Integer> routeStageNos, LensStatus before) {
        ProductionStage stage = ProductionStage.builder().id((long) stageNo).stageNo(stageNo).name("Stage " + stageNo).build();
        sampleExecution.setStage(stage);
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        List<JobLens> lenses = List.of(
                JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(before).build(),
                JobLens.builder().id(12L).productionJob(sampleJob).lensStatus(before).build());
        List<StageExecution> route = routeStageNos.stream()
                .map(no -> StageExecution.builder().stage(ProductionStage.builder().stageNo(no).build()).build())
                .toList();

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(sampleJob.getId())).thenReturn(route);
        lenient().when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(lenses);

        workerStationService.scanFinishStage(1001L, 101L);
        return lenses;
    }

    @Test
    @DisplayName("Hoàn thành Phủ AR đẩy các tròng sang hàng chờ QC2")
    void completingArCoatQueuesQc2() {
        assertThat(finishStage(4, List.of(1, 2, 3, 4, 5), LensStatus.PASS_1))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.WAITING_QC2);
    }

    @Test
    @DisplayName("Hoàn thành Phủ cứng đẩy sang QC2 khi tuyến không có Phủ AR")
    void completingHardCoatWithoutArQueuesQc2() {
        assertThat(finishStage(3, List.of(1, 2, 3, 5), LensStatus.PASS_1))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.WAITING_QC2);
    }

    @Test
    @DisplayName("Hoàn thành Phủ cứng không đẩy sang QC2 khi phía sau còn Phủ AR")
    void completingHardCoatBeforeArKeepsStatus() {
        assertThat(finishStage(3, List.of(1, 2, 3, 4, 5), LensStatus.PASS_1))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.PASS_1);
    }

    @Test
    @DisplayName("Hoàn thành In & Đóng gói vẫn giữ nguyên kết quả QC2")
    void completingPrintingKeepsQc2Result() {
        assertThat(finishStage(5, List.of(1, 2, 3, 4, 5), LensStatus.PASS_2))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.PASS_2);
    }

    @Test
    @DisplayName("Không thể bắt đầu công đoạn 5 khi chưa đủ tất cả tròng đạt QC2")
    void startingStage5BeforeQc2IsRejected() {
        sampleExecution.setStage(ProductionStage.builder().id(5L).stageNo(5).name("Printing & Packing").build());
        sampleExecution.setStatus(StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of(
                JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(LensStatus.PASS_1).build()));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    private void assertStartRejected(int stageNo, LensStatus lensStatus) {
        sampleExecution.setStage(ProductionStage.builder().id((long) stageNo).stageNo(stageNo).name("Stage " + stageNo).build());
        sampleExecution.setStatus(StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(sampleJob.getId())).thenReturn(List.of(
                JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(lensStatus).build()));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("Không thể bắt đầu công đoạn 3 khi chưa đủ tất cả tròng đạt QC1")
    void startingHardCoatBeforeQc1IsRejected() {
        assertStartRejected(3, LensStatus.IN_PRODUCTION);
    }

    @Test
    @DisplayName("Tròng đang Rework không thể bắt đầu công đoạn 5 nếu chưa đạt QC2 lại")
    void reworkedLensCannotStartStage5() {
        assertStartRejected(5, LensStatus.REWORK);
    }

    @Test
    @DisplayName("Rework công đoạn Tạo mặt sẽ đẩy tròng quay lại QC1")
    void reworkedSurfaceGoesBackToQc1() {
        assertThat(finishStage(2, List.of(1, 2, 3, 4, 5), LensStatus.REWORK))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.WAITING_QC1);
    }

    @Test
    @DisplayName("Rework Phủ cứng trên tuyến không có Phủ AR sẽ đẩy tròng quay lại QC2")
    void reworkedLastCoatingGoesBackToQc2() {
        assertThat(finishStage(3, List.of(1, 2, 3, 5), LensStatus.REWORK))
                .allMatch(lens -> lens.getLensStatus() == LensStatus.WAITING_QC2);
    }

    @Test
    @DisplayName("Tròng Rework không thể bắt đầu Phủ cứng khi công đoạn Tạo mặt làm lại chưa xong")
    void reworkedLensCannotSkipSurface() {
        StageExecution surface = StageExecution.builder().id(1000L).productionJob(sampleJob).seq(2)
                .stage(ProductionStage.builder().id(2L).stageNo(2).build())
                .status(StageExecutionStatus.NOT_STARTED).build();
        sampleExecution.setSeq(3);
        sampleExecution.setStage(ProductionStage.builder().id(3L).stageNo(3).name("Hard Coat").build());
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(sampleJob.getId()))
                .thenReturn(List.of(surface, sampleExecution));

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
        verify(stageExecutionRepository, never()).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC_PROD_008 [Abnormal]: Quét kết thúc thất bại khi công đoạn chưa được bấm bắt đầu")
    void scanFinishStage_NotStarted_ThrowsBadRequest() {
        sampleExecution.setStatus(StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));

        assertThatThrownBy(() -> workerStationService.scanFinishStage(1001L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("Hoàn thành nhanh hơn một nửa thời gian chuẩn lưu cờ flagged=true")
    void scanFinishStage_FastCompletion_SetsFlaggedTrue() {
        sampleExecution.setStage(ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build());
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        sampleExecution.setStartedAt(LocalDateTime.now().minusMinutes(2));

        when(productionStepRepository.sumTimedStandardMinutes(1L)).thenReturn(15);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 101L);

        assertThat(finished.isFlagged()).isTrue();
    }

    @Test
    @DisplayName("Hoàn thành trong thời gian bình thường giữ flagged=false")
    void scanFinishStage_NormalDuration_LeavesFlaggedFalse() {
        sampleExecution.setStage(ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build());
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        sampleExecution.setStartedAt(LocalDateTime.now().minusMinutes(10));

        when(productionStepRepository.sumTimedStandardMinutes(1L)).thenReturn(15);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 101L);

        assertThat(finished.isFlagged()).isFalse();
    }

    // --- Only the worker who started completes (GBR-WK-01, UC-WK-02 step 11.2) ---

    @Test
    @DisplayName("UTC_PROD_009 [Abnormal]: Thợ khác quét kết thúc bị từ chối (MSG-CM-23), công đoạn giữ nguyên")
    void scanFinishStage_AnotherWorker_IsRefused() {
        startedBySampleWorker();
        when(employeeRepository.findByUserId(22L))
                .thenReturn(Optional.of(Employee.builder().id(202L).fullName("Thợ khác").build()));

        assertThatThrownBy(() -> workerStationService.scanFinishStage(1001L, 22L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);

        assertThat(ErrorCode.FORBIDDEN.getCode()).isEqualTo("MSG-CM-23");
        assertThat(sampleExecution.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
        assertThat(sampleExecution.getCompletedAt()).isNull();
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC_PROD_010 [Normal]: Thợ đã bắt đầu quét kết thúc thành công")
    void scanFinishStage_WorkerWhoStarted_Success() {
        startedBySampleWorker();
        when(employeeRepository.findByUserId(11L)).thenReturn(Optional.of(sampleWorker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 11L);

        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(finished.getWorker()).isSameAs(sampleWorker);
    }

    private void startedBySampleWorker() {
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        sampleExecution.setWorker(sampleWorker);
        sampleExecution.setStartedAt(LocalDateTime.now().minusMinutes(30));
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
    }

    // --- A JOB closed by the Lab Leader takes no more scans (UC-WK-02 step 11.1) ---

    @Test
    @DisplayName("UTC_PROD_013 [Abnormal]: JOB đã đóng thì quét bắt đầu và kết thúc đều bị từ chối (409)")
    void closedJob_IsRefused() {
        sampleJob.setJobActive(false);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(productionJobRepository.findById(501L)).thenReturn(Optional.of(sampleJob));

        for (Runnable scan : List.<Runnable>of(
                () -> workerStationService.scanStartStage(1001L, 101L),
                () -> workerStationService.scanFinishStage(1001L, 101L),
                () -> workerStationService.startJob(501L, 101L),
                () -> workerStationService.completeJob(501L, 101L))) {
            assertThatThrownBy(scan::run).isInstanceOf(AppException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_STATE_CHANGED);
        }

        assertThat(sampleExecution.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC_PROD_014 [Normal]: Hàng chờ của trạm bỏ công đoạn của JOB đã đóng")
    void stationQueue_LeavesOutClosedJobs() {
        ProductionJob closed = ProductionJob.builder().id(502L).jobNo("JOB-2026-002").jobActive(false).build();
        StageExecution closedRun = StageExecution.builder().id(1002L).productionJob(closed).stage(sampleStage)
                .status(StageExecutionStatus.NOT_STARTED).build();
        sampleExecution.setSeq(1);
        when(stageExecutionRepository.findByStageIdAndStatus(1L, StageExecutionStatus.NOT_STARTED))
                .thenReturn(List.of(sampleExecution, closedRun));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(any()))
                .thenReturn(List.of(sampleExecution));

        assertThat(workerStationService.getStationQueue(1L)).containsExactly(sampleExecution);
    }

    // --- Fast-finish threshold (UC-WK-02 step 12.1, decided 10/12) ---

    private StageExecution finishAfter(int minutes, int seconds, int standardMinutes) {
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        // The few milliseconds the call takes only add to the run, and whole seconds are compared (7:29.x stays 449 s).
        sampleExecution.setStartedAt(LocalDateTime.now().minusMinutes(minutes).minusSeconds(seconds));
        when(productionStepRepository.sumTimedStandardMinutes(1L)).thenReturn(standardMinutes);
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        return workerStationService.scanFinishStage(1001L, 101L);
    }

    @Test
    @DisplayName("T6: chuẩn 15 phút, làm 7 phút 30 giây không bị gắn cờ (so sánh theo giây)")
    void halfOfTheStandardExactlyIsNotFast() {
        StageExecution finished = finishAfter(7, 30, 15);
        assertThat(finished.isFlagged()).isFalse();
        assertThat(finished.getStdMinutesApplied()).isEqualTo(15);
    }

    @Test
    @DisplayName("T6: chuẩn 15 phút, làm 7 phút 29 giây bị gắn cờ làm nhanh")
    void underHalfOfTheStandardIsFast() {
        assertThat(finishAfter(7, 29, 15).isFlagged()).isTrue();
    }

    @Test
    @DisplayName("T6: công đoạn có tổng phút chuẩn bằng 0 không bao giờ bị gắn cờ")
    void zeroStandardIsNeverFast() {
        StageExecution finished = finishAfter(0, 5, 0);
        assertThat(finished.isFlagged()).isFalse();
        assertThat(finished.getStdMinutesApplied()).isZero();
    }

    // --- Missing branches & methods in WorkerStationServiceImpl ---

    @Test
    @DisplayName("UTC030 getStationQueue: trả rỗng khi không có JOB active trong danh sách chờ")
    void getStationQueue_AllInactiveOrEmpty_ReturnsEmpty() {
        when(stageExecutionRepository.findByStageIdAndStatus(1L, StageExecutionStatus.NOT_STARTED))
                .thenReturn(List.of());
        assertThat(workerStationService.getStationQueue(1L)).isEmpty();

        ProductionJob closed = ProductionJob.builder().id(502L).jobNo("JOB-502").jobActive(false).build();
        StageExecution closedRun = StageExecution.builder().id(1002L).productionJob(closed).stage(sampleStage)
                .status(StageExecutionStatus.NOT_STARTED).build();
        when(stageExecutionRepository.findByStageIdAndStatus(1L, StageExecutionStatus.NOT_STARTED))
                .thenReturn(List.of(closedRun));
        assertThat(workerStationService.getStationQueue(1L)).isEmpty();
        verify(stageExecutionRepository, never()).findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(any());
    }

    @Test
    @DisplayName("UTC031 scanStartStage: không chuyển trạng thái đơn khi đơn đã IN_PROCESS hoặc bị thiếu")
    void scanStartStage_OrderAlreadyInProcessOrNullStatus_NoTransition() {
        RxOrder order = RxOrder.builder().id(10L)
                .orderStatus(OrderStatus.builder().id(7L).code("IN_PROCESS").build()).build();
        sampleJob.setOrderItem(OrderItem.builder().id(20L).rxOrder(order).build());
        sampleExecution.setSeq(1);
        sampleWorker.setUser(User.builder().id(11L).build());

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L)).thenReturn(List.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(501L)).thenReturn(List.of());
        when(employeeRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(employeeRepository.findById(101L)).thenReturn(Optional.of(sampleWorker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution started = workerStationService.scanStartStage(1001L, 101L);
        assertThat(started.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());

        // Order item present with null rxOrder
        sampleExecution.setStatus(StageExecutionStatus.NOT_STARTED);
        sampleJob.setOrderItem(OrderItem.builder().id(21L).rxOrder(null).build());
        workerStationService.scanStartStage(1001L, 101L);
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());

        // RxOrder with null orderStatus
        sampleExecution.setStatus(StageExecutionStatus.NOT_STARTED);
        sampleJob.setOrderItem(OrderItem.builder().id(22L).rxOrder(RxOrder.builder().id(11L).build()).build());
        workerStationService.scanStartStage(1001L, 101L);
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
    }

    @Test
    @DisplayName("UTC032 scanStartStage: ném ResourceNotFoundException khi thiếu lượt chạy hoặc thợ")
    void scanStartStage_MissingExecOrWorker_ThrowsNotFound() {
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> workerStationService.scanStartStage(999L, 101L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L)).thenReturn(List.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(501L)).thenReturn(List.of());
        when(employeeRepository.findByUserId(999L)).thenReturn(Optional.empty());
        when(employeeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> workerStationService.scanStartStage(1001L, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTC033 startJob: chọn bước NOT_STARTED đầu tiên sau FINISHED hoặc báo lỗi khi đang IN_PROCESS/hết bước chờ")
    void startJob_Branches() {
        ProductionStage stNull = null;
        StageExecution inProcNullStage = StageExecution.builder().id(1002L).productionJob(sampleJob)
                .stage(stNull).seq(1).status(StageExecutionStatus.IN_PROCESS).build();
        when(productionJobRepository.findById(501L)).thenReturn(Optional.of(sampleJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L))
                .thenReturn(List.of(inProcNullStage));

        assertThatThrownBy(() -> workerStationService.startJob(501L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);

        StageExecution finished1 = StageExecution.builder().id(1000L).productionJob(sampleJob)
                .stage(sampleStage).seq(1).status(StageExecutionStatus.FINISHED).build();
        sampleExecution.setSeq(2);
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L))
                .thenReturn(List.of(finished1, sampleExecution));
        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(jobLensRepository.findByProductionJobId(501L)).thenReturn(List.of());
        when(employeeRepository.findByUserId(101L)).thenReturn(Optional.of(sampleWorker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution started = workerStationService.startJob(501L, 101L);
        assertThat(started.getId()).isEqualTo(1001L);
    }

    @Test
    @DisplayName("UTC034 scanFinishStage: bỏ qua tròng không hợp lệ/khác mắt và xử lý stage null")
    void scanFinishStage_NullStageAndEyeFilter() {
        ProductionStage surface = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        sampleExecution.setStage(surface);
        sampleExecution.setEye("R");
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);

        JobLens cancelledR = JobLens.builder().id(11L).productionJob(sampleJob)
                .orderEye(OrderEye.builder().side(EyeSide.R).build()).lensStatus(LensStatus.CANCELLED).build();
        JobLens activeL = JobLens.builder().id(12L).productionJob(sampleJob)
                .orderEye(OrderEye.builder().side(EyeSide.L).build()).lensStatus(LensStatus.IN_PRODUCTION).build();

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(productionStepRepository.sumTimedStandardMinutes(2L)).thenReturn(10);
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobLensRepository.findByProductionJobId(501L)).thenReturn(List.of(cancelledR, activeL));

        StageExecution finished = workerStationService.scanFinishStage(1001L, 101L);
        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(cancelledR.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(activeL.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);

        // Null stage branch
        sampleExecution.setStage(null);
        sampleExecution.setStatus(StageExecutionStatus.IN_PROCESS);
        StageExecution finishedNullStage = workerStationService.scanFinishStage(1001L, 101L);
        assertThat(finishedNullStage.getStdMinutesApplied()).isZero();
    }

    @Test
    @DisplayName("UTC035 completeJob: bỏ qua bước không phải IN_PROCESS hoặc báo lỗi khi không có bước đang chạy")
    void completeJob_Branches() {
        when(productionJobRepository.findById(501L)).thenReturn(Optional.of(sampleJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L))
                .thenReturn(List.of(sampleExecution));

        assertThatThrownBy(() -> workerStationService.completeJob(501L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC036 holdJobStage: đánh dấu lượt chạy STOPPED kèm lý do hoặc báo lỗi khi không tìm thấy")
    void holdJobStage_SuccessAndNotFound() {
        when(stageExecutionRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> workerStationService.holdJobStage(999L, "Machine down", 101L))
                .isInstanceOf(ResourceNotFoundException.class);

        when(stageExecutionRepository.findById(1001L)).thenReturn(Optional.of(sampleExecution));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        StageExecution stopped = workerStationService.holdJobStage(1001L, "Power outage", 101L);
        assertThat(stopped.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(stopped.getStopReason()).isEqualTo("Power outage");
    }

    @Test
    @DisplayName("UTC037 markLensReadyToDelivery: xử lý thiếu tròng, đã sẵn sàng, không có JOB active và không còn tròng hiệu lực")
    void markLensReadyToDelivery_EdgeBranches() {
        when(jobLensRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> workerStationService.markLensReadyToDelivery(999L))
                .isInstanceOf(ResourceNotFoundException.class);

        RxOrder order = RxOrder.builder().id(10L).build();
        sampleJob.setOrderItem(OrderItem.builder().id(20L).rxOrder(order).build());
        JobLens readyLens = JobLens.builder().id(11L).productionJob(sampleJob)
                .lensStatus(LensStatus.READY_TO_DELIVERY).build();
        when(jobLensRepository.findById(11L)).thenReturn(Optional.of(readyLens));

        // No active jobs -> returns early
        ProductionJob inactiveJob = ProductionJob.builder().id(502L).jobActive(false).build();
        when(productionJobRepository.findByRxOrderId(10L)).thenReturn(List.of(inactiveJob));
        workerStationService.markLensReadyToDelivery(11L);
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());

        // Active job, but effective lenses empty
        when(productionJobRepository.findByRxOrderId(10L)).thenReturn(List.of(sampleJob));
        when(jobLensRepository.findByProductionJobIdIn(List.of(501L))).thenReturn(List.of());
        workerStationService.markLensReadyToDelivery(11L);
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
    }

    @Test
    @DisplayName("UTC038 lookupByJobNo: tìm JOB active, fallback về JOB lịch sử mới nhất hoặc báo không tìm thấy")
    void lookupByJobNo_Branches() {
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("JOB-HIST"))
                .thenReturn(Optional.empty());
        ProductionJob histJob = ProductionJob.builder().id(505L).jobNo("JOB-HIST")
                .status(ProductionJobStatus.COMPLETED).jobActive(false).build();
        when(productionJobRepository.findFirstByJobNoIgnoreCaseOrderByIdDesc("JOB-HIST"))
                .thenReturn(Optional.of(histJob));
        when(jobLensRepository.findByProductionJobId(505L)).thenReturn(List.of(
                JobLens.builder().id(11L).productionJob(histJob)
                        .orderEye(OrderEye.builder().side(EyeSide.R).build())
                        .lensStatus(LensStatus.DELIVERED).build()));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(505L)).thenReturn(List.of());

        StationJobLookupResponse resp = workerStationService.lookupByJobNo("JOB-HIST");
        assertThat(resp.getJobNo()).isEqualTo("JOB-HIST");
        assertThat(resp.getLenses()).hasSize(1);

        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("NO-JOB")).thenReturn(Optional.empty());
        when(productionJobRepository.findFirstByJobNoIgnoreCaseOrderByIdDesc("NO-JOB")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> workerStationService.lookupByJobNo("NO-JOB"))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC039 startJob & markLensReadyToDelivery: phủ trường hợp hết bước chờ và trạng thái tròng không hợp lệ")
    void startJobNoWaitingAndMarkLensInvalidStatus() {
        StageExecution finished = StageExecution.builder().id(1000L).productionJob(sampleJob)
                .stage(sampleStage).seq(1).status(StageExecutionStatus.FINISHED).build();
        when(productionJobRepository.findById(501L)).thenReturn(Optional.of(sampleJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L)).thenReturn(List.of(finished));

        assertThatThrownBy(() -> workerStationService.startJob(501L, 101L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);

        JobLens pass1Lens = JobLens.builder().id(11L).productionJob(sampleJob).lensStatus(LensStatus.PASS_1).build();
        when(jobLensRepository.findById(11L)).thenReturn(Optional.of(pass1Lens));
        assertThatThrownBy(() -> workerStationService.markLensReadyToDelivery(11L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_NOT_READY);
    }
}
