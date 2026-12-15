package vn.ipoms.service.production;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.controller.order.LabOrderOperationController;
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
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
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.order.impl.OrderOperationServiceImpl;
import vn.ipoms.service.order.impl.OrderStateMachineServiceImpl;
import vn.ipoms.service.production.impl.LabOrderServiceImpl;
import vn.ipoms.service.production.impl.ProductionJobServiceImpl;
import vn.ipoms.service.production.impl.WorkerStationServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabOrderPhase1Test {

        @Mock
        private ProductionJobRepository productionJobRepository;
        @Mock
        private JobLensRepository jobLensRepository;
        @Mock
        private StageExecutionRepository stageExecutionRepository;
        @Mock
        private ProductionStageRepository productionStageRepository;
        @Mock
        private RxOrderStageRepository rxOrderStageRepository;
        @Mock
        private OrderItemRepository orderItemRepository;
        @Mock
        private OrderEyeRepository orderEyeRepository;
        @Mock
        private UserRepository userRepository;
        @Mock
        private EmployeeRepository employeeRepository;
        @Mock
        private BlankRepository blankRepository;
        @Mock
        private TechnicalLimitRepository technicalLimitRepository;
        @Mock
        private AttachmentRepository attachmentRepository;
        @Mock
        private SystemParameterRepository systemParameterRepository;
        @Mock
        private RxOrderRepository rxOrderRepository;
        @Mock
        private OrderStatusRepository orderStatusRepository;
        @Mock
        private OrderStatusHistoryRepository orderStatusHistoryRepository;
        @Mock
        private ReasonCategoryRepository reasonCategoryRepository;
        @Mock
        private CannotProduceReportRepository cannotProduceReportRepository;
        @Mock
        private RecallRequestRepository recallRequestRepository;
        @Mock
        private LabDispositionRepository labDispositionRepository;
        @Mock
        private vn.ipoms.repository.warranty.WarrantyRequestRepository warrantyRequestRepository;
        @Mock
        private OrderStateMachineService orderStateMachineService;
        @Mock
        private vn.ipoms.repository.production.ProductionStepRepository productionStepRepository;
        @Mock
        private OrderOperationService orderOperationService;
        @Mock
        private OrderQueryService orderQueryService;
        @Mock
        private ProductionJobService productionJobService;
        @Mock
        private PasswordEncoder passwordEncoder;

        @AfterEach
        void clearSecurity() {
                SecurityContextHolder.clearContext();
        }

        private void authenticateAsLabLeader(Long userId) {
                UserPrincipal principal = UserPrincipal.builder()
                                .id(userId)
                                .username("lablead")
                                .password("pwd")
                                .enabled(true)
                                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_LAB_LEADER")))
                                .build();
                SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        }

        @Test
        @DisplayName("Phase 1: approveAndCreateJob gán đúng blankId được chọn và chuyển đơn sang READY_FOR_PRODUCTION")
        void approveAndCreateJob_AssignsSelectedBlankAndTransitionsToReadyForProduction() {
                ProductionJobServiceImpl service = new ProductionJobServiceImpl(
                                productionJobRepository, jobLensRepository, stageExecutionRepository,
                                productionStageRepository, rxOrderStageRepository, orderItemRepository,
                                orderEyeRepository, userRepository, blankRepository, orderStateMachineService);

                RxOrder order = RxOrder.builder()
                                .id(100L)
                                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                                .build();
                LensProduct lp = LensProduct.builder().id(10L).nameDaisy("Lens A").build();
                OrderItem item = OrderItem.builder().id(200L).rxOrder(order).lensProduct(lp).build();
                OrderEye eyeR = OrderEye.builder().id(301L).orderItem(item).side(EyeSide.R).build();
                User labLead = User.builder().id(5L).username("lablead").build();
                Blank selectedBlank = Blank.builder().id(77L).blankCode("BLK-77").build();
                ProductionStage s1 = ProductionStage.builder().id(1L).stageNo(1).name("Chuẩn bị").build();

                when(orderItemRepository.findById(200L)).thenReturn(Optional.of(item));
                when(userRepository.findById(5L)).thenReturn(Optional.of(labLead));
                when(blankRepository.findById(77L)).thenReturn(Optional.of(selectedBlank));
                when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> {
                        ProductionJob j = inv.getArgument(0);
                        j.setId(500L);
                        return j;
                });
                when(orderEyeRepository.findByOrderItemId(200L)).thenReturn(List.of(eyeR));
                when(productionStageRepository.findById(1L)).thenReturn(Optional.of(s1));
                when(rxOrderStageRepository.existsByIdRxOrderId(100L)).thenReturn(true);

                service.approveAndCreateJob(200L, "LW-001", 77L, null, List.of(1L), 5L);

                ArgumentCaptor<JobLens> lensCaptor = ArgumentCaptor.forClass(JobLens.class);
                verify(jobLensRepository).save(lensCaptor.capture());
                assertThat(lensCaptor.getValue().getBlank()).isEqualTo(selectedBlank);

                verify(orderStateMachineService).transition(
                                eq(100L), eq(OrderStatusCode.READY_FOR_PRODUCTION), any(), eq(5L));
        }

        @Test
        @DisplayName("Phase 1: Worker quét bắt đầu bước đầu tiên tự động chuyển đơn READY_FOR_PRODUCTION -> IN_PROCESS")
        void workerFirstScan_TransitionsReadyForProductionToInProcess() {
                WorkerStationServiceImpl workerService = new WorkerStationServiceImpl(
                                employeeRepository, stageExecutionRepository, jobLensRepository,
                                productionJobRepository, passwordEncoder, orderStateMachineService, productionStepRepository);

                RxOrder order = RxOrder.builder()
                                .id(101L)
                                .orderStatus(OrderStatus.builder().id(6L).code("READY_FOR_PRODUCTION").build())
                                .build();
                OrderItem item = OrderItem.builder().id(201L).rxOrder(order).build();
                ProductionJob job = ProductionJob.builder().id(501L).jobNo("LW-101").orderItem(item).build();
                StageExecution exec = StageExecution.builder()
                                .id(901L)
                                .productionJob(job)
                                .stage(ProductionStage.builder().id(1L).stageNo(1).build())
                                .status(StageExecutionStatus.NOT_STARTED)
                                .build();
                Employee worker = Employee.builder()
                                .id(20L)
                                .user(User.builder().id(30L).username("worker1").build())
                                .build();

                when(stageExecutionRepository.findById(901L)).thenReturn(Optional.of(exec));
                when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(501L)).thenReturn(List.of(exec));
                when(jobLensRepository.findByProductionJobId(501L)).thenReturn(List.of());
                when(employeeRepository.findByUserId(30L)).thenReturn(Optional.of(worker));
                when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));

                workerService.scanStartStage(901L, 30L);

                verify(orderStateMachineService).transition(
                                eq(101L), eq(OrderStatusCode.IN_PROCESS), eq("First stage started"), eq(30L));
        }

        @Test
        @DisplayName("Phase 1: Cannot Produce giữ nguyên trạng thái đơn ở RECEIVED để chờ CS xử lý (không chuyển RETURNED)")
        void reportCannotProduce_KeepsOrderInReceivedStatus() {
                OrderOperationServiceImpl opService = new OrderOperationServiceImpl(
                                rxOrderRepository, orderItemRepository, reasonCategoryRepository,
                                cannotProduceReportRepository, recallRequestRepository, userRepository,
                                orderStateMachineService, rxOrderStageRepository, productionStageRepository,
                                mock(EmailService.class));

                RxOrder order = RxOrder.builder()
                                .id(106L)
                                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                                .build();
                ReasonCategory rc = ReasonCategory.builder().id(1L).name("Vượt ngưỡng kỹ thuật").build();

                when(rxOrderRepository.findByIdAndDeletedFalse(106L)).thenReturn(Optional.of(order));
                when(cannotProduceReportRepository.findByRxOrderId(106L)).thenReturn(List.of());
                when(reasonCategoryRepository.findById(1L)).thenReturn(Optional.of(rc));
                when(cannotProduceReportRepository.save(any(CannotProduceReport.class)))
                                .thenAnswer(inv -> inv.getArgument(0));

                CannotProduceReport report = opService.reportCannotProduce(
                                106L, null, 1L, "Độ cầu vượt giới hạn máy mài hiện tại của xưởng.", null, 5L);

                assertThat(report.getExplanation()).contains("vượt giới hạn");
                verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Phase 1: State Machine cho phép Restore từ CANCELLED về RECEIVED, WAITING_BLANK, READY_FOR_PRODUCTION")
        void orderStateMachine_AllowsRestoreTransitionsFromCancelled() {
                OrderStateMachineServiceImpl sm = new OrderStateMachineServiceImpl(
                                rxOrderRepository, orderStatusRepository, orderStatusHistoryRepository, userRepository);

                assertThat(sm.canTransition(OrderStatusCode.CANCELLED, OrderStatusCode.RECEIVED)).isTrue();
                assertThat(sm.canTransition(OrderStatusCode.CANCELLED, OrderStatusCode.WAITING_BLANK)).isTrue();
                assertThat(sm.canTransition(OrderStatusCode.CANCELLED, OrderStatusCode.READY_FOR_PRODUCTION)).isTrue();
                assertThat(sm.canTransition(OrderStatusCode.CANCELLED, OrderStatusCode.IN_PROCESS)).isFalse();
                assertThat(sm.canTransition(OrderStatusCode.IN_PROCESS, OrderStatusCode.RETURNED)).isFalse();
                assertThat(sm.canTransition(OrderStatusCode.RETURNED, OrderStatusCode.READY_FOR_PRODUCTION)).isFalse();
                assertThat(sm.canTransition(OrderStatusCode.RETURNED, OrderStatusCode.IN_PROCESS)).isFalse();
                assertThat(sm.canTransition(OrderStatusCode.RECEIVED, OrderStatusCode.IN_PROCESS)).isFalse();
                assertThat(sm.canTransition(OrderStatusCode.READY_FOR_PRODUCTION, OrderStatusCode.RETURNED)).isTrue();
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
                                warrantyRequestRepository));
        }

        @Test
        @DisplayName("Phase 1: PUT /production-setup không ghi đè OrderEye.base gốc; POST /release kiểm trùng JOB và trả 409 JOB_NUMBER_IN_USE")
        void controller_SaveDraftDoesNotMutateOrderEye_AndReleaseDetectsDuplicateJob() {
                authenticateAsLabLeader(5L);
                LabOrderServiceImpl spyLabService = newSpyLabOrderService();
                LabOrderOperationController controller = new LabOrderOperationController(
                                orderStateMachineService, orderOperationService, orderQueryService, spyLabService);

                RxOrder order = RxOrder.builder()
                                .id(110L)
                                .orderCode("41001-2611-110")
                                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                                .build();
                LensProduct lp = LensProduct.builder()
                                .id(10L)
                                .nameDaisy("Lens X")
                                .lwCode("PV5UWW")
                                .lensType(LensType.builder().id(1L).code("SV").name("Single Vision").build())
                                .lensDesign(LensDesign.builder().id(1L).name("AS").build())
                                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.60"))
                                                .build())
                                .coating(Coating.builder().id(1L).name("SHMC").hasArCoat(true).build())
                                .build();
                OrderEye eye = OrderEye.builder().id(310L).side(EyeSide.R).base(new BigDecimal("4.50")).build();
                OrderItem item = OrderItem.builder().id(210L).rxOrder(order).lensProduct(lp).eyes(List.of(eye)).build();

                when(rxOrderRepository.findByIdAndDeletedFalse(110L)).thenReturn(Optional.of(order));
                when(orderQueryService.getOrderDetail(110L)).thenReturn(order);
                when(cannotProduceReportRepository.findByRxOrderId(110L)).thenReturn(List.of());
                when(recallRequestRepository.findByRxOrderIdAndStatus(110L, RecallRequestStatus.PENDING))
                                .thenReturn(Optional.empty());
                when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(110L)).thenReturn(List.of(item));
                doReturn(LabOrderSummaryResponse.builder().id(110L).orderCode("41001-2611-110").status("RECEIVED")
                                .build())
                                .when(spyLabService).getLabOrderSummary(110L);

                SaveProductionSetupRequest draftReq = SaveProductionSetupRequest.builder()
                                .stageIds(List.of(1L, 2L, 3L, 4L, 5L))
                                .items(List.of(ProductionSetupItemDraftRequest.builder()
                                                .itemId(210L).jobNumber("LW-DUP").blankId(1L).base(6.0)
                                                .baseChangeReason("Đổi base").build()))
                                .build();

                ProductionSetupResponse savedSetup = controller.saveProductionSetup(110L, draftReq).getData();
                // OrderEye.base must remain 4.50 (requestedBase preserved!)
                assertThat(eye.getBase()).isEqualByComparingTo("4.50");
                assertThat(savedSetup.getItems().get(0).getRequestedBase()).isEqualTo(4.5);
                verify(orderEyeRepository, never()).save(any());

                // Release with an active duplicate jobNo -> 409 JOB_NUMBER_IN_USE + fieldErrors
                List<ProductionStage> stages = List.of(
                                ProductionStage.builder().id(1L).stageNo(1).build(),
                                ProductionStage.builder().id(2L).stageNo(2).build(),
                                ProductionStage.builder().id(3L).stageNo(3).build(),
                                ProductionStage.builder().id(4L).stageNo(4).build(),
                                ProductionStage.builder().id(5L).stageNo(5).build());
                when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(stages);
                when(blankRepository.findCompatibleBlanks(10L)).thenReturn(
                                List.of(Blank.builder().id(1L).blankCode("BLK-01").build()));
                when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("LW-DUP")).thenReturn(Optional.of(
                                ProductionJob.builder().id(999L).jobNo("LW-DUP").jobActive(true).build()));

                assertThatThrownBy(() -> controller.releaseToProduction(110L, draftReq))
                                .isInstanceOf(AppException.class)
                                .satisfies(ex -> {
                                        AppException appEx = (AppException) ex;
                                        assertThat(appEx.getErrorCode()).isEqualTo(ErrorCode.JOB_NUMBER_IN_USE);
                                        assertThat(appEx.getFieldErrors()).hasSize(1);
                                        assertThat(appEx.getFieldErrors().get(0).field())
                                                        .isEqualTo("items[0].jobNumber");
                                        assertThat(appEx.getFieldErrors().get(0).message())
                                                        .isEqualTo("JOB LW-DUP is already open.");
                                });
        }

        @Test
        @DisplayName("Phase 1: Cancel đơn đang IN_PROCESS dừng JOB, và Restore khôi phục về READY_FOR_PRODUCTION")
        void controller_CancelInProcessAndRestoreToReadyForProduction() {
                authenticateAsLabLeader(5L);
                LabOrderServiceImpl spyLabService = newSpyLabOrderService();
                LabOrderOperationController controller = new LabOrderOperationController(
                                orderStateMachineService, orderOperationService, orderQueryService, spyLabService);

                OrderStatus inProcessStatus = OrderStatus.builder().id(7L).code("IN_PROCESS").build();
                OrderStatus cancelledStatus = OrderStatus.builder().id(14L).code("CANCELLED").build();
                RxOrder order = RxOrder.builder().id(120L).orderCode("41001-2611-120").orderStatus(inProcessStatus)
                                .build();
                OrderItem item = OrderItem.builder().id(220L).rxOrder(order).build();
                ProductionJob job = ProductionJob.builder()
                                .id(520L).orderItem(item).jobNo("LW-120").jobActive(true)
                                .status(ProductionJobStatus.ACTIVE).build();
                StageExecution runningExec = StageExecution.builder()
                                .id(920L).productionJob(job).seq(1).status(StageExecutionStatus.IN_PROCESS)
                                .startedAt(LocalDateTime.now().minusMinutes(5)).build();

                when(rxOrderRepository.findByIdAndDeletedFalse(120L)).thenReturn(Optional.of(order));
                when(productionJobRepository.findByRxOrderId(120L)).thenReturn(List.of(job));
                when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(520L))
                                .thenReturn(List.of(runningExec));
                doReturn(LabOrderSummaryResponse.builder().id(120L).status("CANCELLED").build())
                                .when(spyLabService).getLabOrderSummary(120L);

                controller.cancelOrder(120L, Map.of("reason", "Đại lý báo hủy khẩn"));

                assertThat(job.isJobActive()).isFalse();
                assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
                assertThat(runningExec.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
                verify(orderStateMachineService).transition(120L, OrderStatusCode.CANCELLED, "Đại lý báo hủy khẩn", 5L);

                // Now test Restore: order is CANCELLED, previous status was IN_PROCESS ->
                // restores to READY_FOR_PRODUCTION
                order.setOrderStatus(cancelledStatus);
                OrderStatusHistory cancelHist = OrderStatusHistory.builder()
                                .id(1L).rxOrder(order).fromStatus(inProcessStatus).toStatus(cancelledStatus)
                                .reason("Đại lý báo hủy khẩn").changedAt(LocalDateTime.now()).build();
                when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(120L))
                                .thenReturn(List.of(cancelHist));
                when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(120L)).thenReturn(List.of(item));
                when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(220L)).thenReturn(List.of(job));
                when(productionJobRepository.existsByJobNoIgnoreCaseAndJobActiveTrue("LW-120")).thenReturn(false);
                when(jobLensRepository.findByProductionJobId(520L)).thenReturn(List.of());

                controller.restoreOrder(120L);

                assertThat(job.isJobActive()).isTrue();
                assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
                assertThat(runningExec.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
                verify(orderStateMachineService).transition(120L, OrderStatusCode.READY_FOR_PRODUCTION,
                                "Restored order", 5L);
        }

        @Test
        @DisplayName("Phase 1: Record Waiting Blank lưu expectedBlankDate hợp lệ vào RxOrder")
        void controller_RecordWaitingBlankSavesExpectedDate() {
                authenticateAsLabLeader(5L);
                LabOrderServiceImpl spyLabService = newSpyLabOrderService();
                LabOrderOperationController controller = new LabOrderOperationController(
                                orderStateMachineService, orderOperationService, orderQueryService, spyLabService);

                RxOrder order = RxOrder.builder()
                                .id(130L)
                                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                                .build();
                when(rxOrderRepository.findByIdAndDeletedFalse(130L)).thenReturn(Optional.of(order));
                when(cannotProduceReportRepository.findByRxOrderId(130L)).thenReturn(List.of());
                doReturn(LabOrderSummaryResponse.builder().id(130L).status("WAITING_BLANK").build())
                                .when(spyLabService).getLabOrderSummary(130L);

                LocalDate futureDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(3);
                controller.recordWaitingBlank(130L,
                                Map.of("expectedDate", futureDate.toString(), "note", "Chờ phôi 1.67"));

                assertThat(order.getExpectedBlankDate()).isEqualTo(futureDate);
                verify(rxOrderRepository, times(1)).save(order);
                verify(orderStateMachineService).transition(130L, OrderStatusCode.WAITING_BLANK, "Chờ phôi 1.67", 5L);
        }

        @Test
        @DisplayName("Branch 2B: cancelOrder bị chặn 409 RECALL_PENDING nếu đang có yêu cầu thu hồi PENDING")
        void cancelOrder_BlocksWhenRecallPending() {
                LabOrderServiceImpl service = newSpyLabOrderService();
                RxOrder order = RxOrder.builder()
                                .id(140L)
                                .orderCode("41001-2611-140")
                                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                                .build();
                when(rxOrderRepository.findByIdAndDeletedFalse(140L)).thenReturn(Optional.of(order));
                when(recallRequestRepository.findByRxOrderIdAndStatus(140L, RecallRequestStatus.PENDING))
                                .thenReturn(Optional.of(RecallRequest.builder().id(9L).rxOrder(order)
                                                .status(RecallRequestStatus.PENDING).build()));

                assertThatThrownBy(() -> service.cancelOrder(140L, Map.of("reason", "Tạm dừng vì sự cố"), 5L))
                                .isInstanceOf(AppException.class)
                                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                                                .isEqualTo(ErrorCode.RECALL_PENDING));
        }

        @Test
        @DisplayName("Branch 2B: restoreOrder bị chặn cho đơn hủy qua UC-LL-08 hoặc đơn có CannotProduceReport, và restorable=false")
        void restoreOrder_BlocksDispositionCancelAndCannotProduce() {
                LabOrderServiceImpl service = newSpyLabOrderService();
                OrderStatus cancelledStatus = OrderStatus.builder().id(14L).code("CANCELLED").build();
                OrderStatus inProcessStatus = OrderStatus.builder().id(7L).code("IN_PROCESS").build();
                RxOrder order = RxOrder.builder()
                                .id(141L)
                                .orderCode("41001-2611-141")
                                .orderStatus(cancelledStatus)
                                .build();
                OrderStatusHistory cancelHist = OrderStatusHistory.builder()
                                .id(1L).rxOrder(order).fromStatus(inProcessStatus).toStatus(cancelledStatus)
                                .reason("Hỏng cả hai mắt").changedAt(LocalDateTime.now()).build();

                when(rxOrderRepository.findByIdAndDeletedFalse(141L)).thenReturn(Optional.of(order));
                when(cannotProduceReportRepository.findByRxOrderId(141L)).thenReturn(List.of());
                when(labDispositionRepository.existsByOrderIdAndDecision(141L, DispositionDecision.CANCELLED))
                                .thenReturn(true);

                assertThatThrownBy(() -> service.restoreOrder(141L, 5L))
                                .isInstanceOf(AppException.class)
                                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                                                .isEqualTo(ErrorCode.ORDER_STATE_CHANGED));

                when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(141L)).thenReturn(List.of());
                when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(141L)).thenReturn(List.of());
                when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(141L))
                                .thenReturn(List.of(cancelHist));
                LabOrderSummaryResponse summary = service.getLabOrderSummary(141L);
                assertThat(summary.getCancellation()).isNotNull();
                assertThat(summary.getCancellation().isRestorable()).isFalse();

                // CannotProduceReport also blocks restore independently
                when(cannotProduceReportRepository.findByRxOrderId(141L))
                                .thenReturn(List.of(CannotProduceReport.builder().id(1L).explanation("Quá giới hạn")
                                                .createdAt(LocalDateTime.now()).build()));
                assertThatThrownBy(() -> service.restoreOrder(141L, 5L))
                                .isInstanceOf(AppException.class)
                                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                                                .isEqualTo(ErrorCode.ORDER_STATE_CHANGED));
        }
}
