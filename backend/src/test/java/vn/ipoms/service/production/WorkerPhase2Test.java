package vn.ipoms.service.production;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.controller.order.LabOrderOperationController;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.response.production.PackingOrderResponse;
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
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.LabOrderServiceImpl;
import vn.ipoms.service.production.impl.WorkerStationServiceImpl;
import vn.ipoms.service.quality.impl.DefectReportServiceImpl;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkerPhase2Test {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private vn.ipoms.repository.production.ProductionStepRepository productionStepRepository;

    @Mock private DefectReportRepository defectReportRepository;
    @Mock private DefectCodeRepository defectCodeRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private QcInspectionRepository qcInspectionRepository;
    @Mock private UserRepository userRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private vn.ipoms.repository.warranty.WarrantyRequestRepository warrantyRequestRepository;

    @Mock private OrderOperationService orderOperationService;
    @Mock private OrderQueryService orderQueryService;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderEyeRepository orderEyeRepository;
    @Mock private LabOrderService labOrderService;
    @Mock private ProductionJobService productionJobService;
    @Mock private BlankRepository blankRepository;
    @Mock private TechnicalLimitRepository technicalLimitRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private OrderStatusRepository orderStatusRepository;
    @Mock private CannotProduceReportRepository cannotProduceReportRepository;
    @Mock private RecallRequestRepository recallRequestRepository;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private ReasonCategoryRepository reasonCategoryRepository;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long userId, String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = vn.ipoms.security.UserPrincipal.builder().id(userId).authorities(authorities).build();
        var auth = new UsernamePasswordAuthenticationToken(principal, "token", authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("1-Click Complete: sets stage execution to FINISHED, completedAt now, and ngQty = 0")
    void test1ClickComplete() {
        WorkerStationServiceImpl service = new WorkerStationServiceImpl(
                employeeRepository, stageExecutionRepository, jobLensRepository,
                productionJobRepository, passwordEncoder, orderStateMachineService, productionStepRepository
        );

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").build();
        ProductionStage stage = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        StageExecution exec = StageExecution.builder()
                .id(101L)
                .productionJob(job)
                .stage(stage)
                .seq(1)
                .status(StageExecutionStatus.IN_PROCESS)
                .build();

        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(exec));
        when(stageExecutionRepository.findById(101L)).thenReturn(Optional.of(exec));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        StageExecution result = service.completeJob(10L, 5L);

        assertThat(result.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(result.getNgQty()).isEqualTo(0);
        assertThat(result.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("Gate G1: Scanning seq 2 when seq 1 is not FINISHED throws BAD_REQUEST")
    void testGateG1_SequentialExecutionBlocked() {
        WorkerStationServiceImpl service = new WorkerStationServiceImpl(
                employeeRepository, stageExecutionRepository, jobLensRepository,
                productionJobRepository, passwordEncoder, orderStateMachineService, productionStepRepository
        );

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").build();
        ProductionStage stage1 = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        ProductionStage stage2 = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();

        StageExecution exec1 = StageExecution.builder()
                .id(101L).productionJob(job).stage(stage1).seq(1)
                .status(StageExecutionStatus.NOT_STARTED).build();
        StageExecution exec2 = StageExecution.builder()
                .id(102L).productionJob(job).stage(stage2).seq(2)
                .status(StageExecutionStatus.NOT_STARTED).build();

        when(stageExecutionRepository.findById(102L)).thenReturn(Optional.of(exec2));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(exec1, exec2));

        assertThatThrownBy(() -> service.scanStartStage(102L, 5L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(appEx.getArgs()[0].toString()).contains("Công đoạn trước chưa hoàn thành");
                });
    }

    @Test
    @DisplayName("Gate G3: Starting Stage 3 (Hard Coat) blocked if lenses not PASS_1")
    void testGateG3_Qc1PassRequiredBeforeStage3() {
        WorkerStationServiceImpl service = new WorkerStationServiceImpl(
                employeeRepository, stageExecutionRepository, jobLensRepository,
                productionJobRepository, passwordEncoder, orderStateMachineService, productionStepRepository
        );

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").build();
        ProductionStage stage1 = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        ProductionStage stage2 = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        ProductionStage stage3 = ProductionStage.builder().id(3L).stageNo(3).name("Hard Coat").build();

        StageExecution exec1 = StageExecution.builder()
                .id(101L).productionJob(job).stage(stage1).seq(1)
                .status(StageExecutionStatus.FINISHED).build();
        StageExecution exec2 = StageExecution.builder()
                .id(102L).productionJob(job).stage(stage2).seq(2)
                .status(StageExecutionStatus.FINISHED).build();
        StageExecution exec3 = StageExecution.builder()
                .id(103L).productionJob(job).stage(stage3).seq(3)
                .status(StageExecutionStatus.NOT_STARTED).build();

        OrderEye eyeR = OrderEye.builder().id(301L).side(EyeSide.R).build();
        JobLens lensR = JobLens.builder().id(201L).productionJob(job).orderEye(eyeR).lensStatus(LensStatus.WAITING_QC1).build();

        when(stageExecutionRepository.findById(103L)).thenReturn(Optional.of(exec3));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(exec1, exec2, exec3));
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lensR));

        assertThatThrownBy(() -> service.scanStartStage(103L, 5L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(appEx.getArgs()[0].toString()).contains("Tròng kính chưa đạt kiểm định QC1 (PASS_1)");
                });

        // Now test success when lens is PASS_1
        lensR.setLensStatus(LensStatus.PASS_1);
        Employee worker = Employee.builder().id(5L).build();
        when(employeeRepository.findByUserId(5L)).thenReturn(Optional.of(worker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecution started = service.scanStartStage(103L, 5L);
        assertThat(started.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
    }

    @Test
    @DisplayName("Worker Defect Report: stops execution, records completedAt and ngQty")
    void testWorkerDefectReport_NgQtyRecorded() {
        DefectReportServiceImpl service = new DefectReportServiceImpl(
                defectReportRepository, labDispositionRepository, productionJobRepository,
                jobLensRepository, stageExecutionRepository, productionStageRepository,
                defectCodeRepository, employeeRepository, userRepository,
                qcInspectionRepository, attachmentRepository, null
        );

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").status(ProductionJobStatus.ACTIVE).build();
        OrderEye eyeR = OrderEye.builder().id(301L).side(EyeSide.R).build();
        OrderEye eyeL = OrderEye.builder().id(302L).side(EyeSide.L).build();
        JobLens lensR = JobLens.builder().id(201L).productionJob(job).orderEye(eyeR).lensStatus(LensStatus.IN_PRODUCTION).build();
        JobLens lensL = JobLens.builder().id(202L).productionJob(job).orderEye(eyeL).lensStatus(LensStatus.IN_PRODUCTION).build();

        ProductionStage stage = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
        StageExecution exec = StageExecution.builder()
                .id(101L).productionJob(job).stage(stage).seq(1)
                .status(StageExecutionStatus.IN_PROCESS).build();

        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lensR, lensL));

        DefectCode code = DefectCode.builder().id(1L).code("SCRATCH").name("Trầy xước").build();
        when(defectCodeRepository.findById(1L)).thenReturn(Optional.of(code));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage));

        Employee worker = Employee.builder().id(5L).department("PRODUCTION").build();
        when(employeeRepository.findByUserId(5L)).thenReturn(Optional.of(worker));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(exec));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        when(defectReportRepository.save(any())).thenAnswer(inv -> {
            DefectReport dr = inv.getArgument(0);
            dr.setId(999L);
            return dr;
        });

        ReportDefectRequest body = ReportDefectRequest.builder()
                .eye("R")
                .defectCodeId(1L)
                .originStageId(2L)
                .description("Trầy mặt trước")
                .build();

        service.reportDefect(10L, body, null, 5L);

        assertThat(exec.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(exec.getNgQty()).isEqualTo(1);
        assertThat(exec.getCompletedAt()).isNotNull();
        assertThat(exec.getStopReason()).isEqualTo("Trầy mặt trước");
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
    }

    private LabOrderServiceImpl newSpyLabOrderService() {
        return spy(new LabOrderServiceImpl(
                rxOrderRepository, orderItemRepository, orderEyeRepository,
                cannotProduceReportRepository, recallRequestRepository, orderStatusHistoryRepository,
                reasonCategoryRepository, productionJobRepository, productionStageRepository,
                stageExecutionRepository, jobLensRepository, blankRepository, technicalLimitRepository,
                attachmentRepository, systemParameterRepository, employeeRepository, userRepository,
                orderStateMachineService, orderOperationService, orderQueryService,
                productionJobService, new ObjectMapper(), labDispositionRepository,
                warrantyRequestRepository
        ));
    }

    @Test
    @DisplayName("Gate G5: readyToDelivery throws 409 ORDER_NOT_READY if any lens is not PASS_2")
    void testGateG5_ReadyToDelivery_NotReadyThrows409() {
        authenticate(1L, "WORKER");

        LabOrderOperationController controller = new LabOrderOperationController(
                orderStateMachineService, orderOperationService, orderQueryService, newSpyLabOrderService()
        );

        OrderStatus inProcessStatus = OrderStatus.builder().code("IN_PROCESS").build();
        RxOrder order = RxOrder.builder().id(50L).orderCode("RX-001").orderStatus(inProcessStatus).build();

        when(orderQueryService.getOrderDetail(50L)).thenReturn(order);

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").jobActive(true).build();
        when(productionJobRepository.findByRxOrderId(50L)).thenReturn(List.of(job));

        OrderEye eyeR = OrderEye.builder().id(301L).side(EyeSide.R).build();
        JobLens lens = JobLens.builder().id(201L).productionJob(job).orderEye(eyeR).lensStatus(LensStatus.WAITING_QC2).build();
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lens));

        assertThatThrownBy(() -> controller.readyToDelivery(50L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_READY);
                });
    }

    @Test
    @DisplayName("Gate G5: readyToDelivery is rejected while stage 5 is not finished, even after QC2 PASS")
    void testGateG5_ReadyToDelivery_PackingStageNotFinished() {
        authenticate(1L, "WORKER");

        LabOrderOperationController controller = new LabOrderOperationController(
                orderStateMachineService, orderOperationService, orderQueryService, newSpyLabOrderService()
        );

        OrderStatus inProcessStatus = OrderStatus.builder().code("IN_PROCESS").build();
        RxOrder order = RxOrder.builder().id(50L).orderCode("RX-001").orderStatus(inProcessStatus).build();
        when(orderQueryService.getOrderDetail(50L)).thenReturn(order);

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").jobActive(true).build();
        when(productionJobRepository.findByRxOrderId(50L)).thenReturn(List.of(job));
        lenient().when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(
                JobLens.builder().id(201L).productionJob(job).lensStatus(LensStatus.PASS_2).build()));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(
                StageExecution.builder().status(StageExecutionStatus.NOT_STARTED).build()));

        assertThatThrownBy(() -> controller.readyToDelivery(50L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_NOT_READY);
    }

    @Test
    @DisplayName("Gate G5: readyToDelivery succeeds when all active lenses have PASS_2")
    void testGateG5_ReadyToDelivery_Success() {
        authenticate(1L, "WORKER");

        LabOrderServiceImpl spyLabService = newSpyLabOrderService();
        LabOrderOperationController controller = new LabOrderOperationController(
                orderStateMachineService, orderOperationService, orderQueryService, spyLabService
        );

        OrderStatus inProcessStatus = OrderStatus.builder().code("IN_PROCESS").build();
        RxOrder order = RxOrder.builder().id(50L).orderCode("RX-001").orderStatus(inProcessStatus).build();

        when(orderQueryService.getOrderDetail(50L)).thenReturn(order);

        ProductionJob job = ProductionJob.builder().id(10L).jobNo("JOB-001").jobActive(true).build();
        when(productionJobRepository.findByRxOrderId(50L)).thenReturn(List.of(job));

        OrderEye eyeR = OrderEye.builder().id(301L).side(EyeSide.R).build();
        OrderEye eyeL = OrderEye.builder().id(302L).side(EyeSide.L).build();
        JobLens lensR = JobLens.builder().id(201L).productionJob(job).orderEye(eyeR).lensStatus(LensStatus.PASS_2).build();
        JobLens lensL = JobLens.builder().id(202L).productionJob(job).orderEye(eyeL).lensStatus(LensStatus.PASS_2).build();
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lensR, lensL));

        PackingOrderResponse expectedPacking = PackingOrderResponse.builder()
                .id(50L)
                .orderCode("RX-001")
                .status("READY_TO_DELIVERY")
                .canMarkReady(true)
                .jobCount(1)
                .finishedJobCount(1)
                .pendingLenses(Collections.emptyList())
                .build();
        doReturn(expectedPacking).when(spyLabService).getPackingOrder(50L);

        var response = controller.readyToDelivery(50L);

        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.READY_TO_DELIVERY);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.READY_TO_DELIVERY);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.COMPLETED);
        verify(orderStateMachineService).transition(eq(50L), eq(OrderStatusCode.READY_TO_DELIVERY), any(), eq(1L));
        assertThat(response.getData().isCanMarkReady()).isTrue();
    }
}
