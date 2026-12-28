package vn.ipoms.service.production;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.request.production.WaitingBlankRequest;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.exception.AppException;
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
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.service.catalog.impl.BlankLookupServiceImpl;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.order.impl.OrderOperationServiceImpl;
import vn.ipoms.service.production.impl.LabOrderServiceImpl;
import vn.ipoms.service.production.impl.ProductionJobServiceImpl;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A lens with no blank in the current conversion table (GBR-SA-01): blank suggestions come only from that table
 * (GBR-LL-02, GBR-LL-08), so no blank of the catalog is picked in its place. The Lab Leader records Waiting Blank
 * (UC-LL-13) or Cannot produce (UC-LL-03) instead.
 */
@ExtendWith(MockitoExtension.class)
class NoSuggestedBlankTest {

    private static final Long LENS_WITHOUT_BLANK = 20L;
    private static final Long LAB_LEADER = 5L;

    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private RxOrderStageRepository rxOrderStageRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderEyeRepository orderEyeRepository;
    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private BlankRepository blankRepository;
    @Mock private TechnicalLimitRepository technicalLimitRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private ReasonCategoryRepository reasonCategoryRepository;
    @Mock private CannotProduceReportRepository cannotProduceReportRepository;
    @Mock private RecallRequestRepository recallRequestRepository;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private OrderOperationService orderOperationService;
    @Mock private OrderQueryService orderQueryService;
    @Mock private ProductionJobService productionJobService;

    private final Blank firstBlankOfCatalog = Blank.builder().id(1L).blankCode("BLK-CR39-156-BASE4").build();

    private ProductionJobServiceImpl newJobService() {
        return new ProductionJobServiceImpl(productionJobRepository, jobLensRepository, stageExecutionRepository,
                productionStageRepository, rxOrderStageRepository, orderItemRepository, orderEyeRepository,
                userRepository, blankRepository, orderStateMachineService);
    }

    private LabOrderServiceImpl newSpyLabOrderService() {
        return spy(new LabOrderServiceImpl(rxOrderRepository, orderItemRepository, orderEyeRepository,
                cannotProduceReportRepository, recallRequestRepository, orderStatusHistoryRepository,
                reasonCategoryRepository, productionJobRepository, productionStageRepository,
                stageExecutionRepository, jobLensRepository, blankRepository, technicalLimitRepository,
                attachmentRepository, systemParameterRepository, employeeRepository, userRepository,
                orderStateMachineService, orderOperationService, orderQueryService, productionJobService,
                new ObjectMapper(), labDispositionRepository, warrantyRequestRepository));
    }

    private RxOrder receivedOrder(Long id) {
        return RxOrder.builder()
                .id(id)
                .orderCode("DLR-DN-003-2611-" + id)
                .orderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build())
                .build();
    }

    private OrderItem itemWithoutBlank(Long id, RxOrder order) {
        LensProduct lens = LensProduct.builder().id(LENS_WITHOUT_BLANK).nameDaisy("SV P-VIEW 1.60").build();
        OrderItem item = OrderItem.builder().id(id).rxOrder(order).lensProduct(lens).build();
        item.setEyes(List.of(OrderEye.builder().id(id * 10).orderItem(item).side(EyeSide.R).build()));
        return item;
    }

    @Test
    @DisplayName("POST /production-jobs: lens without a conversion blank is refused, no JOB, no blank of the catalog")
    void createJobWithoutBlankIdRefusesWhenLensHasNoConversionBlank() {
        RxOrder order = receivedOrder(100L);
        OrderItem item = itemWithoutBlank(200L, order);
        when(orderItemRepository.findById(200L)).thenReturn(Optional.of(item));
        when(userRepository.findById(LAB_LEADER)).thenReturn(Optional.of(User.builder().id(LAB_LEADER).build()));
        when(blankRepository.findCompatibleBlanks(LENS_WITHOUT_BLANK)).thenReturn(List.of());
        // The catalog does hold blanks: the old code took the first of them.
        lenient().when(blankRepository.findAll()).thenReturn(List.of(firstBlankOfCatalog));
        lenient().when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> newJobService().approveAndCreateJob(200L, "J-1", null, List.of(), LAB_LEADER))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode().name())
                        .isEqualTo("NO_SUGGESTED_BLANK"));

        verify(blankRepository, never()).findAll();
        verify(productionJobRepository, never()).save(any());
        verify(jobLensRepository, never()).save(any());
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
    }

    @Test
    @DisplayName("POST /production-jobs: without blankId the first conversion blank of the lens is used")
    void createJobWithoutBlankIdUsesFirstConversionBlank() {
        RxOrder order = receivedOrder(101L);
        LensProduct lens = LensProduct.builder().id(10L).build();
        OrderItem item = OrderItem.builder().id(201L).rxOrder(order).lensProduct(lens).build();
        OrderEye eye = OrderEye.builder().id(2011L).orderItem(item).side(EyeSide.R).build();
        Blank suggested = Blank.builder().id(77L).blankCode("BLK-77").build();
        when(orderItemRepository.findById(201L)).thenReturn(Optional.of(item));
        when(userRepository.findById(LAB_LEADER)).thenReturn(Optional.of(User.builder().id(LAB_LEADER).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(suggested));
        when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderEyeRepository.findByOrderItemId(201L)).thenReturn(List.of(eye));
        when(productionStageRepository.findById(1L))
                .thenReturn(Optional.of(ProductionStage.builder().id(1L).stageNo(1).build()));
        when(rxOrderStageRepository.existsByIdRxOrderId(101L)).thenReturn(true);

        newJobService().approveAndCreateJob(201L, "J-2", null, List.of(1L), LAB_LEADER);

        ArgumentCaptor<JobLens> lens1 = ArgumentCaptor.forClass(JobLens.class);
        verify(jobLensRepository).save(lens1.capture());
        assertThat(lens1.getValue().getBlank()).isSameAs(suggested);
    }

    @Test
    @DisplayName("Setup opens for a lens without a conversion blank, and its blank suggestions are an empty list")
    void setupOpensWithEmptyBlankSuggestions() {
        LabOrderServiceImpl service = newSpyLabOrderService();
        RxOrder order = receivedOrder(110L);
        OrderItem item = itemWithoutBlank(210L, order);
        when(orderQueryService.getOrderDetail(110L)).thenReturn(order);
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(110L)).thenReturn(List.of(item));
        doReturn(LabOrderSummaryResponse.builder().id(110L).status("RECEIVED").build())
                .when(service).getLabOrderSummary(110L);
        when(blankRepository.findCompatibleBlanks(LENS_WITHOUT_BLANK)).thenReturn(List.of());

        ProductionSetupResponse setup = service.getProductionSetup(110L);

        assertThat(setup.getItems()).singleElement()
                .satisfies(row -> assertThat(row.getLensId()).isEqualTo(LENS_WITHOUT_BLANK));
        assertThat(new BlankLookupServiceImpl(blankRepository).suggestions(LENS_WITHOUT_BLANK)).isEmpty();
    }

    @Test
    @DisplayName("Waiting Blank is still recorded for an order whose lens has no conversion blank")
    void waitingBlankStillRecorded() {
        LabOrderServiceImpl service = newSpyLabOrderService();
        RxOrder order = receivedOrder(130L);
        when(rxOrderRepository.findByIdAndDeletedFalse(130L)).thenReturn(Optional.of(order));
        doReturn(LabOrderSummaryResponse.builder().id(130L).status("WAITING_BLANK").build())
                .when(service).getLabOrderSummary(130L);
        LocalDate expected = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(3);

        service.recordWaitingBlank(130L,
                WaitingBlankRequest.builder().expectedDate(expected).note("Chưa có phôi").build(),
                LAB_LEADER);

        assertThat(order.getExpectedBlankDate()).isEqualTo(expected);
        verify(orderStateMachineService)
                .transition(130L, OrderStatusCode.WAITING_BLANK, "Chưa có phôi", LAB_LEADER);
        verifyNoInteractions(blankRepository);
    }

    @Test
    @DisplayName("Cannot produce is still recorded for an order whose lens has no conversion blank")
    void cannotProduceStillRecorded() {
        OrderOperationServiceImpl operations = new OrderOperationServiceImpl(rxOrderRepository, orderItemRepository,
                reasonCategoryRepository, cannotProduceReportRepository, recallRequestRepository, userRepository,
                orderStateMachineService, rxOrderStageRepository, productionStageRepository,
                mock(EmailService.class));
        RxOrder order = receivedOrder(140L);
        when(rxOrderRepository.findByIdAndDeletedFalse(140L)).thenReturn(Optional.of(order));
        when(cannotProduceReportRepository.findByRxOrderId(140L)).thenReturn(List.of());
        when(reasonCategoryRepository.findById(1L))
                .thenReturn(Optional.of(ReasonCategory.builder().id(1L).name("No Compatible Blank Available").build()));
        when(cannotProduceReportRepository.save(any(CannotProduceReport.class))).thenAnswer(inv -> inv.getArgument(0));

        CannotProduceReport report = operations.reportCannotProduce(
                140L, null, 1L, "Tròng chưa có phôi quy đổi trong danh mục.", null, LAB_LEADER);

        assertThat(report.getExplanation()).contains("phôi quy đổi");
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
        verifyNoInteractions(blankRepository);
    }

    @Test
    @DisplayName("Release is refused for a lens without a conversion blank: no JOB, order status unchanged")
    void releaseRefusedWhenLensHasNoConversionBlank() {
        LabOrderServiceImpl service = newSpyLabOrderService();
        RxOrder order = receivedOrder(150L);
        OrderItem item = itemWithoutBlank(250L, order);
        when(rxOrderRepository.findByIdAndDeletedFalse(150L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(150L)).thenReturn(List.of(item));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(
                ProductionStage.builder().id(1L).stageNo(1).build(),
                ProductionStage.builder().id(2L).stageNo(2).build(),
                ProductionStage.builder().id(3L).stageNo(3).build(),
                ProductionStage.builder().id(5L).stageNo(5).build()));
        when(blankRepository.findCompatibleBlanks(LENS_WITHOUT_BLANK)).thenReturn(List.of());
        // The old code accepted any coded blank of the catalog for such a lens.
        lenient().when(blankRepository.findAll()).thenReturn(List.of(firstBlankOfCatalog));
        lenient().doReturn(LabOrderSummaryResponse.builder().id(150L).status("READY_FOR_PRODUCTION").build())
                .when(service).getLabOrderSummary(150L);
        SaveProductionSetupRequest request = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(250L).jobNumber("J2611-015").blankId(firstBlankOfCatalog.getId()).build()))
                .build();

        assertThatThrownBy(() -> service.releaseToProduction(150L, request, LAB_LEADER))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode().name()).isEqualTo("VALIDATION_FAILED");
                    assertThat(appEx.getFieldErrors()).extracting(error -> error.field())
                            .containsExactly("items[0].blankId");
                });

        verify(productionJobService, never())
                .approveAndCreateJob(anyLong(), any(), any(), any(), any(), any());
        verify(orderOperationService, never()).setOrderStages(any(), any(), any());
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
        assertThat(order.getOrderStatus().getCode()).isEqualTo("RECEIVED");
    }

    @Test
    @DisplayName("Remake of an old JOB keeps the parent's blank when the lens has no conversion blank (demo order 56)")
    void remakeKeepsParentBlank() {
        RxOrder order = RxOrder.builder().id(160L).build();
        OrderItem item = itemWithoutBlank(260L, order);
        OrderEye eyeR = item.getEyes().get(0);
        OrderEye eyeL = OrderEye.builder().id(2602L).orderItem(item).side(EyeSide.L).build();
        Blank parentBlank = Blank.builder().id(55L).blankCode("BLK-PARENT").build();
        ProductionJob parent = ProductionJob.builder().id(300L).orderItem(item).jobNo("J2611-011")
                .attemptNo(1).attemptType(AttemptType.ORIGINAL).jobActive(true)
                .status(ProductionJobStatus.ACTIVE).build();
        JobLens lensR = JobLens.builder().id(401L).productionJob(parent).orderEye(eyeR).blank(parentBlank)
                .lensStatus(LensStatus.IN_PRODUCTION).build();
        JobLens lensL = JobLens.builder().id(402L).productionJob(parent).orderEye(eyeL).blank(parentBlank)
                .lensStatus(LensStatus.IN_PRODUCTION).build();
        when(productionJobRepository.findById(300L)).thenReturn(Optional.of(parent));
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(260L)).thenReturn(List.of(parent));
        when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(LAB_LEADER)).thenReturn(Optional.of(User.builder().id(LAB_LEADER).build()));
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(orderEyeRepository.findByOrderItemId(260L)).thenReturn(List.of(eyeR, eyeL));

        newJobService().createRemakeJob(300L, "RMK-56", null, null, "R", true, LAB_LEADER);

        ArgumentCaptor<JobLens> saved = ArgumentCaptor.forClass(JobLens.class);
        verify(jobLensRepository).save(saved.capture());
        assertThat(saved.getValue().getBlank()).isSameAs(parentBlank);
        verify(blankRepository, never()).findCompatibleBlanks(any());
        verify(blankRepository, never()).findAll();
    }
}
