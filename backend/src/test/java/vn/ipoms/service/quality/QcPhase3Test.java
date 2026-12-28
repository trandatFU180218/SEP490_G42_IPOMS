package vn.ipoms.service.quality;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.controller.quality.DefectReportOperationController;
import vn.ipoms.dto.request.quality.DispositionRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.*;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.impl.DefectReportServiceImpl;
import vn.ipoms.service.quality.impl.LabDispositionServiceImpl;
import vn.ipoms.service.quality.impl.QcInspectionServiceImpl;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QcPhase3Test {

    @Mock
    private DefectReportRepository defectReportRepository;
    @Mock
    private QcInspectionRepository qcInspectionRepository;
    @Mock
    private DefectCodeRepository defectCodeRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private LabDispositionRepository labDispositionRepository;
    @Mock
    private BlankRepository blankRepository;
    @Mock
    private vn.ipoms.repository.common.AttachmentRepository attachmentRepository;
    @Mock
    private ProductionJobService productionJobService;
    @Mock
    private OrderStateMachineService orderStateMachineService;

    @InjectMocks
    private QcInspectionServiceImpl qcInspectionService;

    private DefectReportServiceImpl defectReportService;
    private LabDispositionServiceImpl labDispositionService;

    private RxOrder order;
    private OrderItem orderItem;
    private ProductionJob job;
    private JobLens lensR;
    private JobLens lensL;
    private ProductionStage stage1;
    private ProductionStage stage2;
    private ProductionStage stage3;
    private ProductionStage stage4;
    private ProductionStage stage5;
    private StageExecution exec1;
    private StageExecution exec2;
    private StageExecution exec3;
    private StageExecution exec4;
    private StageExecution exec5;
    private User labLeaderUser;
    private Employee qcEmployee;
    private DefectCode defectCode;

    @BeforeEach
    void setUp() {
        defectReportService = new DefectReportServiceImpl(
                defectReportRepository,
                labDispositionRepository,
                productionJobRepository,
                jobLensRepository,
                stageExecutionRepository,
                productionStageRepository,
                defectCodeRepository,
                employeeRepository,
                userRepository,
                qcInspectionRepository,
                attachmentRepository,
                null
        );

        labDispositionService = new LabDispositionServiceImpl(
                labDispositionRepository,
                defectReportRepository,
                productionStageRepository,
                stageExecutionRepository,
                jobLensRepository,
                blankRepository,
                userRepository,
                productionJobRepository,
                productionJobService,
                orderStateMachineService
        );

        order = RxOrder.builder().id(100L).orderCode("ORD-100").build();
        orderItem = OrderItem.builder().id(200L).rxOrder(order).build();
        job = ProductionJob.builder().id(300L).jobNo("JOB-300").orderItem(orderItem).status(ProductionJobStatus.ACTIVE).jobActive(true).build();

        OrderEye eyeR = OrderEye.builder().id(401L).side(EyeSide.R).build();
        OrderEye eyeL = OrderEye.builder().id(402L).side(EyeSide.L).build();

        lensR = JobLens.builder().id(501L).productionJob(job).orderEye(eyeR).lensStatus(LensStatus.IN_PRODUCTION).build();
        lensL = JobLens.builder().id(502L).productionJob(job).orderEye(eyeL).lensStatus(LensStatus.IN_PRODUCTION).build();

        stage1 = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        stage2 = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        stage3 = ProductionStage.builder().id(3L).stageNo(3).name("Hard Coat").build();
        stage4 = ProductionStage.builder().id(4L).stageNo(4).name("AR Coat").build();
        stage5 = ProductionStage.builder().id(5L).stageNo(5).name("Packing").build();

        exec1 = StageExecution.builder().id(11L).productionJob(job).stage(stage1).seq(1).status(StageExecutionStatus.FINISHED).build();
        exec2 = StageExecution.builder().id(12L).productionJob(job).stage(stage2).seq(2).status(StageExecutionStatus.FINISHED).build();
        exec3 = StageExecution.builder().id(13L).productionJob(job).stage(stage3).seq(3).status(StageExecutionStatus.IN_PROCESS).build();
        exec4 = StageExecution.builder().id(14L).productionJob(job).stage(stage4).seq(4).status(StageExecutionStatus.NOT_STARTED).build();
        exec5 = StageExecution.builder().id(15L).productionJob(job).stage(stage5).seq(5).status(StageExecutionStatus.NOT_STARTED).build();

        labLeaderUser = User.builder().id(80L).username("lablead").build();
        qcEmployee = Employee.builder().id(90L).fullName("QC Inspector").build();
        defectCode = DefectCode.builder().id(70L).code("SCRATCH").name("Trầy xước").build();
    }

    @Test
    @DisplayName("QC Pass with measurement readings saves readings to QcInspection")
    void testPassJobQcWithReadings() {
        lensR.setLensStatus(LensStatus.WAITING_QC1);
        lensL.setLensStatus(LensStatus.WAITING_QC1);
        when(productionJobRepository.findById(300L)).thenReturn(Optional.of(job));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(exec1, exec2, exec3, exec4, exec5));
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(employeeRepository.findById(90L)).thenReturn(Optional.of(qcEmployee));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> inv.getArgument(0));

        QcJobPassRequest body = QcJobPassRequest.builder()
                .checkpoint("QC1")
                .eyes(List.of(QcJobPassRequest.QcEyeReadingRequest.builder()
                        .eye("R")
                        .measuredSph(new BigDecimal("-2.50"))
                        .measuredCyl(new BigDecimal("-0.75"))
                        .measuredAxis(180)
                        .remarks("Pass standard")
                        .build()))
                .build();

        qcInspectionService.passJobQc(300L, 90L, body);

        verify(qcInspectionRepository, times(2)).save(argThat(qc -> {
            if ("R".equals(qc.getJobLens().getOrderEye().getSide().name())) {
                assertThat(qc.getMeasuredSph()).isEqualByComparingTo(new BigDecimal("-2.50"));
                assertThat(qc.getMeasuredCyl()).isEqualByComparingTo(new BigDecimal("-0.75"));
                assertThat(qc.getMeasuredAxis()).isEqualTo(180);
                assertThat(qc.getRemarks()).isEqualTo("Pass standard");
            }
            return true;
        }));
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.PASS_1);
    }

    @Test
    @DisplayName("Worker report defect goes directly to Lab Leader (AWAITING_LAB_DECISION) and locks lenses to FAIL_1")
    void testWorkerReportDefectDirectToLab() {
        Employee workerEmp = Employee.builder().id(88L).fullName("Worker 1").department("PRODUCTION").build();
        when(productionJobRepository.findById(300L)).thenReturn(Optional.of(job));
        when(defectReportRepository.existsOpenByProductionJobId(300L)).thenReturn(false);
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(defectCodeRepository.findById(70L)).thenReturn(Optional.of(defectCode));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage2));
        when(employeeRepository.findByUserId(88L)).thenReturn(Optional.of(workerEmp));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(exec1, exec2, exec3, exec4, exec5));
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(inv -> {
            DefectReport saved = inv.getArgument(0);
            saved.setId(999L);
            return saved;
        });

        ReportDefectRequest body = ReportDefectRequest.builder()
                .eye("R")
                .defectCodeId(70L)
                .originStageId(2L)
                .responsibleEmployeeId(88L)
                .description("Phát hiện xước mặt trước")
                .qcRecommendation("REWORK")
                .build();

        var resp = defectReportService.reportDefect(300L, body, null, 88L);

        assertThat(resp.getSource()).isEqualTo(DefectSource.WORKER);
        assertThat(resp.getQcRecommendation()).isEqualTo("REWORK");
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);

        DefectReport stored = DefectReport.builder()
                .id(999L).productionJob(job).source(DefectSource.WORKER).eye("R")
                .qcRecommendation("REWORK").defectCode(defectCode).responsibleStage(stage2)
                .responsibleWorker(workerEmp).reportedBy(workerEmp).build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(stored));
        var detail = defectReportService.getDefectReportDetail(999L);
        assertThat(detail.getStatus()).isEqualTo("AWAITING_LAB_DECISION");
        assertThat(detail.getCheckpoint()).isNull();
    }

    @Test
    @DisplayName("Lab Leader Rework: rejected if target stage is not 2 or 3")
    void testReworkInvalidStage() {
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));
        when(productionStageRepository.findById(1L)).thenReturn(Optional.of(stage1));

        assertThatThrownBy(() -> labDispositionService.executeRework(999L, 1L, "Rework to stage 1", 80L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getArgs()[0].toString()).contains("Chỉ cho phép Rework về công đoạn 2"));
    }

    @Test
    @DisplayName("Lab Leader Rework: rejected if AR Coat (stage 4) already finished")
    void testReworkArCoatFinishedBlocked() {
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage2));
        when(userRepository.findById(80L)).thenReturn(Optional.of(labLeaderUser));
        exec4.setStatus(StageExecutionStatus.FINISHED);
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(exec1, exec2, exec3, exec4, exec5));

        assertThatThrownBy(() -> labDispositionService.executeRework(999L, 2L, "Rework surface", 80L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getArgs()[0].toString()).contains("phủ phản quang (AR Coat)"));
    }

    @Test
    @DisplayName("T1 Rework on one eye: earlier runs keep worker, times and NG; new rows linked to the decision; only that eye REWORK")
    void testReworkSuccess() {
        Employee surfaceWorker = Employee.builder().id(88L).fullName("Worker 1").build();
        java.time.LocalDateTime start = java.time.LocalDateTime.of(2026, 11, 20, 8, 0);
        java.time.LocalDateTime end = java.time.LocalDateTime.of(2026, 11, 20, 8, 40);
        exec2.setWorker(surfaceWorker);
        exec2.setStartedAt(start);
        exec2.setCompletedAt(end);
        exec2.setNgQty(1);
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).eye("L").build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage2));
        when(userRepository.findById(80L)).thenReturn(Optional.of(labLeaderUser));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(new ArrayList<>(List.of(exec1, exec2, exec3, exec4, exec5)));
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(labDispositionRepository.save(any(LabDisposition.class))).thenAnswer(inv -> inv.getArgument(0));

        LabDisposition disp = labDispositionService.executeRework(999L, 2L, "Tái mài bóng công đoạn 2", 80L);

        assertThat(disp.getDecision()).isEqualTo(DispositionDecision.REWORK);
        assertThat(disp.getEye()).isEqualTo("L");
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.REWORK);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        // The original Surface run is history: untouched.
        assertThat(exec2.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(exec2.getWorker()).isSameAs(surfaceWorker);
        assertThat(exec2.getStartedAt()).isEqualTo(start);
        assertThat(exec2.getCompletedAt()).isEqualTo(end);
        assertThat(exec2.getNgQty()).isEqualTo(1);
        assertThat(exec2.isRework()).isFalse();
        // New Not started rows from the return stage (2) to the last stage touched (3), for the left eye only.
        var saved = org.mockito.ArgumentCaptor.forClass(StageExecution.class);
        verify(stageExecutionRepository, atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(StageExecution::getSeq).containsExactly(2, 3);
        assertThat(saved.getAllValues()).allSatisfy(row -> {
            assertThat(row.getId()).isNull();
            assertThat(row.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
            assertThat(row.isRework()).isTrue();
            assertThat(row.getEye()).isEqualTo("L");
            assertThat(row.getLabDisposition()).isSameAs(disp);
            assertThat(row.getWorker()).isNull();
        });
        verify(orderStateMachineService).transition(eq(100L), eq(OrderStatusCode.IN_PROCESS), anyString(), eq(80L));
    }

    @Test
    @DisplayName("Lab Leader Reject: requires reason length >= 20 characters")
    void testRejectReasonLengthValidation() {
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));

        assertThatThrownBy(() -> labDispositionService.executeReject(999L, "Ngắn quá", 80L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getArgs()[0].toString()).contains("20 ký tự"));
    }

    @Test
    @DisplayName("Cancelling the last item cancels the order")
    void testRejectSuccess() {
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).eye("BOTH").build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));
        when(userRepository.findById(80L)).thenReturn(Optional.of(labLeaderUser));
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(exec1, exec2, exec3, exec4, exec5));
        when(labDispositionRepository.save(any(LabDisposition.class))).thenAnswer(inv -> inv.getArgument(0));

        String validReason = "Lỗi độ cầu lệch quá lớn, không còn phôi phù hợp để gia công lại";
        LabDisposition disp = labDispositionService.executeReject(999L, validReason, 80L);

        assertThat(disp.getDecision()).isEqualTo(DispositionDecision.CANCELLED);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(exec3.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(exec4.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        assertThat(exec5.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        assertThat(exec2.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(job.getOrderItem().getRxOrder().getCloseReason()).isEqualTo(validReason);
        verify(orderStateMachineService).transition(eq(100L), eq(OrderStatusCode.CANCELLED), eq(validReason), eq(80L));
    }

    @Test
    @DisplayName("DefectReportOperationController rejects unsupported disposition decision values with 400")
    void testDecideDispositionUnsupportedDecision() {
        var controller = new DefectReportOperationController(mock(DefectReportService.class), labDispositionService);
        var req = new DispositionRequest();
        req.setDecision("UNKNOWN_MODE");
        req.setReason("Lý do bất kỳ dài hơn 20 ký tự");
        var authorities = java.util.List.of(
                new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_LAB_LEADER"));
        var labLeader = vn.ipoms.security.UserPrincipal.builder().id(80L).authorities(authorities).build();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        labLeader, null, authorities));

        try {
            assertThatThrownBy(() -> controller.decideDisposition(999L, req))
                    .isInstanceOf(AppException.class)
                    .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Lab Leader Remake: rejects if job number is in use by another active job")
    void testRemakeJobNumberInUse() {
        DefectReport report = DefectReport.builder().id(999L).productionJob(job).build();
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(report));
        when(userRepository.findById(80L)).thenReturn(Optional.of(labLeaderUser));

        ProductionJob anotherActive = ProductionJob.builder().id(305L).jobNo("JOB-ACTIVE").jobActive(true).build();
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("JOB-ACTIVE")).thenReturn(Optional.of(anotherActive));

        assertThatThrownBy(() -> labDispositionService.executeRemake(999L, "JOB-ACTIVE", "Remake job", 80L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.JOB_NUMBER_IN_USE));
    }

    @Test
    @DisplayName("QC report defect saves per-eye lensmeter readings and returns inspections in detail response")
    void testQcReportDefectSavesAndReturnsPerEyeReadings() {
        lensR.setLensStatus(LensStatus.WAITING_QC2);
        lensL.setLensStatus(LensStatus.WAITING_QC2);
        // QC reports must name the responsible worker (UC-QC-02, MSG-QC-04).
        when(employeeRepository.findById(88L)).thenReturn(Optional.of(Employee.builder().id(88L).fullName("Worker 1").build()));
        when(productionJobRepository.findById(300L)).thenReturn(Optional.of(job));
        when(defectReportRepository.existsOpenByProductionJobId(300L)).thenReturn(false);
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(defectCodeRepository.findById(70L)).thenReturn(Optional.of(defectCode));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage2));
        when(employeeRepository.findByUserId(90L)).thenReturn(Optional.of(qcEmployee));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(exec1, exec2, exec3, exec4, exec5));

        List<QcInspection> savedInspections = new ArrayList<>();
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(inv -> {
            QcInspection qi = inv.getArgument(0);
            qi.setId((long) (savedInspections.size() + 1));
            savedInspections.add(qi);
            return qi;
        });
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(inv -> {
            DefectReport dr = inv.getArgument(0);
            dr.setId(1001L);
            return dr;
        });

        ReportDefectRequest body = ReportDefectRequest.builder()
                .eye("L")
                .defectCodeId(70L)
                .originStageId(2L)
                .description("Sai độ mắt trái")
                .qcRecommendation("REMAKE")
                .responsibleEmployeeId(88L)
                .inspection(QcJobPassRequest.builder()
                        .checkpoint("QC2")
                        .eyes(List.of(
                                QcJobPassRequest.QcEyeReadingRequest.builder()
                                        .eye("R").result("PASS")
                                        .measuredSph(new BigDecimal("-2.00"))
                                        .measuredCyl(new BigDecimal("-0.50"))
                                        .measuredAxis(90).build(),
                                QcJobPassRequest.QcEyeReadingRequest.builder()
                                        .eye("L").result("FAIL")
                                        .measuredSph(new BigDecimal("-2.75"))
                                        .measuredCyl(new BigDecimal("-0.75"))
                                        .measuredAxis(82).build()
                        ))
                        .build())
                .build();

        defectReportService.reportDefect(300L, body, null, 90L);

        assertThat(savedInspections).hasSize(2);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.FAIL_2);

        QcInspection inspR = savedInspections.stream().filter(i -> i.getJobLens().getId().equals(501L)).findFirst().orElseThrow();
        QcInspection inspL = savedInspections.stream().filter(i -> i.getJobLens().getId().equals(502L)).findFirst().orElseThrow();
        assertThat(inspR.getResult()).isEqualTo(QcResult.PASS);
        assertThat(inspR.getMeasuredSph()).isEqualByComparingTo("-2.00");
        assertThat(inspL.getResult()).isEqualTo(QcResult.FAIL);
        assertThat(inspL.getMeasuredSph()).isEqualByComparingTo("-2.75");
        assertThat(inspL.getMeasuredCyl()).isEqualByComparingTo("-0.75");
        assertThat(inspL.getMeasuredAxis()).isEqualTo(82);

        DefectReport stored = DefectReport.builder()
                .id(1001L).productionJob(job).qcInspection(inspL).source(DefectSource.QC).eye("L")
                .qcRecommendation("REMAKE").defectCode(defectCode).responsibleStage(stage2)
                .reportedBy(qcEmployee).description("Sai độ mắt trái").build();
        when(defectReportRepository.findById(1001L)).thenReturn(Optional.of(stored));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(501L)).thenReturn(List.of(inspR));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(502L)).thenReturn(List.of(inspL));

        var detail = defectReportService.getDefectReportDetail(1001L);
        assertThat(detail.getCheckpoint()).isEqualTo("QC2");
        assertThat(detail.getFailLevel()).isEqualTo("FAIL_2");
        assertThat(detail.getInspections()).hasSize(2);
        assertThat(detail.getInspections().get(0).getEye()).isEqualTo("R");
        assertThat(detail.getInspections().get(0).getResult()).isEqualTo("PASS");
        assertThat(detail.getInspections().get(1).getEye()).isEqualTo("L");
        assertThat(detail.getInspections().get(1).getResult()).isEqualTo("FAIL");
        assertThat(detail.getInspections().get(1).getMeasuredSph()).isEqualByComparingTo("-2.75");
        assertThat(detail.getInspections().get(1).getMeasuredAxis()).isEqualTo(82);
    }
}
