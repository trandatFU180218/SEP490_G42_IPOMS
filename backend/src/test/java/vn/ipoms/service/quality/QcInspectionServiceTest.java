package vn.ipoms.service.quality;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.*;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.quality.impl.QcInspectionServiceImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QcInspectionServiceTest {

    @Mock
    private QcInspectionRepository qcInspectionRepository;
    @Mock
    private DefectReportRepository defectReportRepository;
    @Mock
    private DefectCodeRepository defectCodeRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private OrderStateMachineService orderStateMachineService;

    @InjectMocks
    private QcInspectionServiceImpl qcInspectionService;

    private JobLens sampleLens;
    private Employee sampleQcInspector;
    private DefectCode sampleDefectCode;
    private ProductionStage sampleStage;

    @BeforeEach
    void setUp() {
        RxOrder rxOrder = RxOrder.builder().id(901L)
                .orderStatus(OrderStatus.builder().code(OrderStatusCode.IN_PROCESS.name()).build()).build();
        OrderItem orderItem = OrderItem.builder().id(801L).rxOrder(rxOrder).build();
        ProductionJob job = ProductionJob.builder().id(701L).orderItem(orderItem).build();

        sampleLens = JobLens.builder()
                .id(601L)
                .productionJob(job)
                .lensStatus(LensStatus.IN_PRODUCTION)
                .build();

        sampleQcInspector = Employee.builder()
                .id(201L)
                .employeeCode("QC-001")
                .fullName("Tran Van QC")
                .build();

        sampleDefectCode = DefectCode.builder()
                .id(301L)
                .code("DEF_SCRATCH")
                .name("Trầy xước bề mặt")
                .build();

        sampleStage = ProductionStage.builder()
                .id(2L)
                .stageNo(2)
                .name("Mài bóng (Polishing)")
                .build();

        surfaceWorker = Employee.builder().id(101L).fullName("Surface worker").build();
        surfaceRun = StageExecution.builder().id(5001L).productionJob(job).stage(sampleStage).seq(2)
                .status(StageExecutionStatus.FINISHED).worker(surfaceWorker)
                .startedAt(SURFACE_START).completedAt(SURFACE_END).build();
    }

    private static final java.time.LocalDateTime SURFACE_START = java.time.LocalDateTime.of(2026, 12, 9, 8, 0);
    private static final java.time.LocalDateTime SURFACE_END = java.time.LocalDateTime.of(2026, 12, 9, 8, 40);
    private Employee surfaceWorker;
    private StageExecution surfaceRun;

    // --- submitQcPass ---

    @Test
    @DisplayName("UTC_QC_001 [Normal]: QC xác nhận ĐẠT tại trạm QC1 chuyển trạng thái sang PASS_1")
    void submitQcPass_QC1_Success() {
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));
        when(employeeRepository.findById(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> inv.getArgument(0));

        QcInspection result = qcInspectionService.submitQcPass(
                601L, QcCheckpoint.QC1,
                new BigDecimal("-2.00"), new BigDecimal("-0.50"), 90,
                "Quang học đạt chuẩn ISO 8980-1", 201L
        );

        assertThat(result).isNotNull();
        assertThat(result.getResult()).isEqualTo(QcResult.PASS);
        assertThat(sampleLens.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        verify(jobLensRepository).save(sampleLens);
    }

    @Test
    @DisplayName("UTC_QC_002 [Normal]: QC xác nhận ĐẠT tại trạm QC2 chuyển trạng thái sang PASS_2")
    void submitQcPass_QC2_Success() {
        sampleLens.setLensStatus(LensStatus.WAITING_QC2);
        var arCoat = StageExecution.builder().stage(ProductionStage.builder().stageNo(4).build())
                .status(StageExecutionStatus.FINISHED).build();
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(arCoat));
        when(employeeRepository.findById(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> inv.getArgument(0));

        QcInspection result = qcInspectionService.submitQcPass(
                601L, QcCheckpoint.QC2,
                new BigDecimal("-2.00"), new BigDecimal("-0.50"), 90,
                "Váng AR đạt chuẩn", 201L
        );

        assertThat(result.getResult()).isEqualTo(QcResult.PASS);
        assertThat(sampleLens.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        verify(jobLensRepository).save(sampleLens);
    }

    @Test
    void qc2BeforeArCoatFinishesIsRejected() {
        sampleLens.setLensStatus(LensStatus.WAITING_QC2);
        var arCoat = StageExecution.builder().stage(ProductionStage.builder().stageNo(4).build())
                .status(StageExecutionStatus.IN_PROCESS).build();
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(arCoat));

        assertThatThrownBy(() -> qcInspectionService.submitQcPass(
                601L, QcCheckpoint.QC2, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, 201L))
                .isInstanceOf(vn.ipoms.exception.AppException.class);
        verifyNoInteractions(qcInspectionRepository);
    }

    @Test
    @DisplayName("UTC_QC_003 [Abnormal]: Xác nhận ĐẠT thất bại khi không tìm thấy tròng kính (JobLensId không tồn tại)")
    void submitQcPass_LensNotFound_ThrowsResourceNotFound() {
        when(jobLensRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> qcInspectionService.submitQcPass(
                999L, QcCheckpoint.QC1,
                new BigDecimal("-2.00"), new BigDecimal("-0.50"), 90,
                "OK", 201L
        )).isInstanceOf(ResourceNotFoundException.class);
    }

    // --- submitQcFail ---

    @Test
    @DisplayName("UTC_QC_004 [Normal]: QC lập biên bản sự cố lỗi tại QC1 chuyển trạng thái sang FAIL_1")
    void submitQcFail_QC1_Success() {
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(employeeRepository.findById(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(defectCodeRepository.findById(301L)).thenReturn(Optional.of(sampleDefectCode));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(sampleStage));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> inv.getArgument(0));
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        when(employeeRepository.findById(101L)).thenReturn(Optional.of(surfaceWorker));
        DefectReport report = qcInspectionService.submitQcFail(
                601L, QcCheckpoint.QC1,
                new BigDecimal("-2.25"), new BigDecimal("-0.75"), 85,
                301L, 2L, 101L, "Trầy xước nặng sau đánh bóng", 201L
        );
        assertThat(report.getResponsibleWorker()).isSameAs(surfaceWorker);

        assertThat(report).isNotNull();
        assertThat(report.getDefectCode().getCode()).isEqualTo("DEF_SCRATCH");
        assertThat(sampleLens.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(sampleLens.getProductionJob().getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(sampleLens.getProductionJob().getOrderItem().getRxOrder().getOrderStatus().getCode())
                .isEqualTo(OrderStatusCode.IN_PROCESS.name());
    }

    @Test
    @DisplayName("UTC_QC_005 [Abnormal]: Báo lỗi thất bại khi không tìm thấy mã lỗi (DefectCode không hợp lệ)")
    void submitQcFail_DefectCodeNotFound_ThrowsResourceNotFound() {
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(employeeRepository.findById(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(defectCodeRepository.findById(999L)).thenReturn(Optional.empty());
        when(employeeRepository.findById(101L)).thenReturn(Optional.of(surfaceWorker));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        assertThatThrownBy(() -> qcInspectionService.submitQcFail(
                601L, QcCheckpoint.QC1,
                new BigDecimal("-2.00"), new BigDecimal("-0.50"), 90,
                999L, 2L, 101L, "Mô tả lỗi", 201L
        )).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("T8: a QC defect report without a responsible worker is refused (MSG-QC-04)")
    void qcFailWithoutResponsibleWorkerIsRefused() {
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        assertThatThrownBy(() -> qcInspectionService.submitQcFail(
                601L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0, 301L, 2L, "x", 201L))
                .hasFieldOrPropertyWithValue("errorCode", vn.ipoms.exception.ErrorCode.VALIDATION_FAILED);
        verifyNoInteractions(qcInspectionRepository, defectReportRepository);
    }

    // --- QC1 needs Surface finished for the eye; QC1 never closes it (UC-QC-01, decided 10/12) ---

    @Test
    @DisplayName("T5: QC1 PASS while Surface is still in process is refused and Surface is left to the worker")
    void qc1PassBeforeSurfaceFinishesIsRefused() {
        surfaceRun.setStatus(StageExecutionStatus.IN_PROCESS);
        surfaceRun.setCompletedAt(null);
        sampleLens.setLensStatus(LensStatus.WAITING_QC1);
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        assertThatThrownBy(() -> qcInspectionService.submitQcPass(
                601L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, 201L))
                .isInstanceOf(vn.ipoms.exception.AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", vn.ipoms.exception.ErrorCode.SURFACE_NOT_FINISHED);
        verifyNoInteractions(qcInspectionRepository);
        verify(stageExecutionRepository, never()).save(any());
        assertThat(surfaceRun.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
        assertThat(surfaceRun.getWorker()).isSameAs(surfaceWorker);
        assertThat(sampleLens.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
    }

    @Test
    @DisplayName("T5: QC1 FAIL while Surface is not finished is refused too")
    void qc1FailBeforeSurfaceFinishesIsRefused() {
        surfaceRun.setStatus(StageExecutionStatus.NOT_STARTED);
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        assertThatThrownBy(() -> qcInspectionService.submitQcFail(
                601L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0, 301L, 2L, "x", 201L))
                .hasFieldOrPropertyWithValue("errorCode", vn.ipoms.exception.ErrorCode.SURFACE_NOT_FINISHED);
        verifyNoInteractions(qcInspectionRepository, defectReportRepository);
    }

    @Test
    @DisplayName("T5: passing the whole pair (barcode / pair button) goes through the same check")
    void qc1PairPassBeforeSurfaceFinishesIsRefused() {
        surfaceRun.setStatus(StageExecutionStatus.IN_PROCESS);
        sampleLens.setLensStatus(LensStatus.WAITING_QC1);
        when(productionJobRepository.findById(701L)).thenReturn(Optional.of(sampleLens.getProductionJob()));
        when(jobLensRepository.findByProductionJobId(701L)).thenReturn(List.of(sampleLens));
        // passJobQc takes the inspector's employee id, already resolved from the signed-in account.
        when(employeeRepository.findById(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));

        assertThatThrownBy(() -> qcInspectionService.passJobQc(701L, 201L, null))
                .hasFieldOrPropertyWithValue("errorCode", vn.ipoms.exception.ErrorCode.SURFACE_NOT_FINISHED);
        verifyNoInteractions(qcInspectionRepository);
    }

    @Test
    @DisplayName("T5: QC1 PASS after Surface keeps the worker, Start and Complete of the Surface run; no run for QC")
    void qc1PassRecordsTheResultOnly() {
        sampleLens.setLensStatus(LensStatus.WAITING_QC1);
        when(jobLensRepository.findById(601L)).thenReturn(Optional.of(sampleLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(701L)).thenReturn(List.of(surfaceRun));
        when(employeeRepository.findByUserId(201L)).thenReturn(Optional.of(sampleQcInspector));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> inv.getArgument(0));

        qcInspectionService.submitQcPass(601L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, 201L);

        assertThat(sampleLens.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(surfaceRun.getWorker()).isSameAs(surfaceWorker);
        assertThat(surfaceRun.getStartedAt()).isEqualTo(SURFACE_START);
        assertThat(surfaceRun.getCompletedAt()).isEqualTo(SURFACE_END);
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("T5: after a one-eye Rework the eye's latest Surface run decides; the other eye keeps its earlier run")
    void latestSurfaceRunOfTheEyeDecides() {
        var gate = (java.util.function.BiFunction<List<StageExecution>, String, Boolean>)
                vn.ipoms.service.production.QcGatePolicy::surfaceFinished;
        StageExecution reworkR = StageExecution.builder().id(5002L).productionJob(sampleLens.getProductionJob())
                .stage(sampleStage).seq(2).eye("R").rework(true).status(StageExecutionStatus.NOT_STARTED).build();
        List<StageExecution> runs = List.of(surfaceRun, reworkR);
        assertThat(gate.apply(runs, "R")).isFalse();
        assertThat(gate.apply(runs, "L")).isTrue();
        assertThat(gate.apply(runs, "BOTH")).isFalse();
        reworkR.setStatus(StageExecutionStatus.FINISHED);
        assertThat(gate.apply(runs, "R")).isTrue();
        assertThat(gate.apply(runs, "BOTH")).isTrue();
        assertThat(gate.apply(List.of(), "R")).isFalse();
    }
}
