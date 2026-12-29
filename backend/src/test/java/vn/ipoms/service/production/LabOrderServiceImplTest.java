package vn.ipoms.service.production;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.production.CancelOrderRequest;
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.request.production.WaitingBlankRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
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
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.LabOrderServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabOrderServiceImplTest {

    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderEyeRepository orderEyeRepository;
    @Mock private CannotProduceReportRepository cannotProduceReportRepository;
    @Mock private RecallRequestRepository recallRequestRepository;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private ReasonCategoryRepository reasonCategoryRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private BlankRepository blankRepository;
    @Mock private TechnicalLimitRepository technicalLimitRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private OrderOperationService orderOperationService;
    @Mock private OrderQueryService orderQueryService;
    @Mock private ProductionJobService productionJobService;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;

    private LabOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new LabOrderServiceImpl(
                rxOrderRepository, orderItemRepository, orderEyeRepository,
                cannotProduceReportRepository, recallRequestRepository, orderStatusHistoryRepository,
                reasonCategoryRepository, productionJobRepository, productionStageRepository,
                stageExecutionRepository, jobLensRepository, blankRepository, technicalLimitRepository,
                attachmentRepository, systemParameterRepository, employeeRepository, userRepository,
                orderStateMachineService, orderOperationService, orderQueryService,
                productionJobService, new ObjectMapper(), labDispositionRepository, warrantyRequestRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(long userId, String username) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId).username(username).password("pwd").enabled(true)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_LAB_LEADER"))).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private RxOrder order(long id, String statusCode) {
        return RxOrder.builder()
                .id(id)
                .orderCode("ORD-" + id)
                .orderStatus(OrderStatus.builder().id(4L).code(statusCode).build())
                .requestedDate(LocalDate.of(2026, 12, 30))
                .build();
    }

    private List<ProductionStage> defaultStages() {
        return List.of(
                ProductionStage.builder().id(1L).stageNo(1).name("Prep").build(),
                ProductionStage.builder().id(2L).stageNo(2).name("Surface").build(),
                ProductionStage.builder().id(3L).stageNo(3).name("Hard Coat").build(),
                ProductionStage.builder().id(4L).stageNo(4).name("AR Coat").build(),
                ProductionStage.builder().id(5L).stageNo(5).name("Packing").build());
    }

    private OrderItem item(long itemId, RxOrder order, BigDecimal base) {
        LensProduct lp = LensProduct.builder()
                .id(10L).nameDaisy("SV 1.60").lwCode("LW160")
                .lensType(LensType.builder().id(1L).name("Single Vision").build())
                .lensDesign(LensDesign.builder().id(1L).name("AS").build())
                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.60")).build())
                .coating(Coating.builder().id(1L).name("SHMC").hasArCoat(true).build())
                .build();
        OrderEye eyeR = OrderEye.builder().id(itemId * 10 + 1).side(EyeSide.R).base(base)
                .sph(new BigDecimal("-2.00")).cyl(new BigDecimal("-0.50")).axis(90).build();
        OrderItemService svc = OrderItemService.builder()
                .additionalService(AdditionalService.builder().mandatoryOverLimit(true).build()).build();
        OrderItem oi = OrderItem.builder().id(itemId).rxOrder(order).lensProduct(lp)
                .frameA(new BigDecimal("52")).frameB(new BigDecimal("40")).frameC(new BigDecimal("18"))
                .mirrorColor("Silver").quantity(2).services(List.of(svc)).build();
        oi.setEyes(List.of(eyeR));
        return oi;
    }

    // --- getLabOrders & getLabOrderSummary ---

    @Test
    @DisplayName("UTC001 getLabOrders: sorts by dueDate ASC/DESC and cancelledAt ASC/DESC and maps batch summaries")
    void getLabOrders_SortsAndBatchMapping() {
        RxOrder o1 = order(1L, "WAITING_BLANK");
        o1.setExpectedBlankDate(LocalDate.of(2026, 12, 31));
        RxOrder o2 = order(2L, "CANCELLED");
        User u5 = User.builder().id(5L).username("lab5").build();
        User u6 = User.builder().id(6L).username("lab6").build();

        when(productionJobRepository.searchLabOrdersDueAsc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(o1, o2)));
        when(productionJobRepository.countOrderItemsByRxOrderIdIn(List.of(1L, 2L)))
                .thenReturn(List.<Object[]>of(new Object[]{1L, 2L}, new Object[]{2L, 1L}));
        when(productionJobRepository.findCannotProduceByRxOrderIdIn(List.of(1L, 2L))).thenReturn(List.of(
                CannotProduceReport.builder().id(1L).rxOrder(o1).createdBy(5L)
                        .reasonCategory(ReasonCategory.builder().id(2L).build()).explanation("Out of range").build()));
        when(productionJobRepository.findRecallsByRxOrderIdIn(List.of(1L, 2L))).thenReturn(List.of(
                RecallRequest.builder().id(1L).rxOrder(o1).status(RecallRequestStatus.PENDING).build(),
                RecallRequest.builder().id(2L).rxOrder(o2).status(RecallRequestStatus.DECLINED).build()));
        when(productionJobRepository.findStatusHistoriesByRxOrderIdIn(List.of(1L, 2L))).thenReturn(List.of(
                OrderStatusHistory.builder().id(1L).rxOrder(o1)
                        .toStatus(OrderStatus.builder().code("WAITING_BLANK").build()).reason("Wait blank").build(),
                OrderStatusHistory.builder().id(2L).rxOrder(o2)
                        .fromStatus(OrderStatus.builder().code("RECEIVED").build())
                        .toStatus(OrderStatus.builder().code("CANCELLED").build())
                        .changedBy(u6).reason("Cancelled").changedAt(LocalDateTime.now()).build()));
        when(productionJobRepository.findEmployeesByUserIdIn(anyCollection())).thenReturn(List.of(
                Employee.builder().id(50L).user(u5).fullName("Lab Lead 5").build()));
        when(productionJobRepository.findUsersByIdIn(Set.of(6L))).thenReturn(List.of(u6));

        Page<LabOrderSummaryResponse> page = service.getLabOrders(
                null, List.of("WAITING_BLANK", "CANCELLED"), null, PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent().get(0).getWaitingBlankNote()).isEqualTo("Wait blank");
        assertThat(page.getContent().get(0).getCannotProduce().getReportedBy()).isEqualTo("Lab Lead 5");
        assertThat(page.getContent().get(1).getCancellation().getCancelledBy()).isEqualTo("lab6");

        // Empty allowed statuses (invalid statusCodes) -> empty page without DB call
        assertThat(service.getLabOrders(null, List.of("DRAFT", " "), null, PageRequest.of(0, 10))).isEmpty();

        // DueDate DESC & CancelledAt ASC/DESC branches
        when(productionJobRepository.searchLabOrdersDueDesc(anyCollection(), eq(true), eq("%ord%"), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(productionJobRepository.searchLabOrdersCancelledAsc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(Page.empty());
        when(productionJobRepository.searchLabOrdersCancelledDesc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(Page.empty());

        service.getLabOrders("ORD", null, true, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "dueDate")));
        service.getLabOrders(null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "cancelledAt")));
        service.getLabOrders(null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "cancelledAt")));
    }

    @Test
    @DisplayName("UTC002 getLabOrderSummary: throws ResourceNotFoundException when order missing")
    void getLabOrderSummary_NotFound() {
        when(rxOrderRepository.findByIdAndDeletedFalse(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getLabOrderSummary(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- getPackingOrders & getPackingOrder ---

    @Test
    @DisplayName("UTC003 getPackingOrders & getPackingOrder: maps finished and pending packing orders")
    void packingOrders_FoundAndNotFound() {
        RxOrder o = order(1L, "IN_PROCESS");
        OrderItem oi = OrderItem.builder().id(10L).rxOrder(o).build();
        ProductionJob activeJob = ProductionJob.builder().id(100L).jobNo("J-1").orderItem(oi).jobActive(true).build();
        JobLens lensR = JobLens.builder().id(1L).productionJob(activeJob)
                .orderEye(OrderEye.builder().side(EyeSide.R).build()).lensStatus(LensStatus.PASS_2).build();
        JobLens lensCancelled = JobLens.builder().id(2L).productionJob(activeJob)
                .orderEye(OrderEye.builder().side(EyeSide.L).build()).lensStatus(LensStatus.CANCELLED).build();
        StageExecution finishedExec = StageExecution.builder().id(1L).productionJob(activeJob).seq(1)
                .status(StageExecutionStatus.FINISHED).build();

        when(productionJobRepository.searchPackingOrders(eq("%ord%"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(o)));
        when(productionJobRepository.findByRxOrderIdIn(List.of(1L))).thenReturn(List.of(activeJob));
        when(jobLensRepository.findByProductionJobIdIn(List.of(100L))).thenReturn(List.of(lensR, lensCancelled));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(100L)))
                .thenReturn(List.of(finishedExec));

        Page<PackingOrderResponse> page = service.getPackingOrders("ORD", PageRequest.of(0, 10));
        assertThat(page.getContent()).singleElement().satisfies(p -> {
            assertThat(p.isCanMarkReady()).isTrue();
            assertThat(p.getFinishedJobCount()).isEqualTo(1);
        });

        when(rxOrderRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getPackingOrder(999L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.RESOURCE_NOT_FOUND);
    }

    // --- getProductionSetup & saveProductionSetup ---

    @Test
    @DisplayName("UTC004 getProductionSetup & saveProductionSetup: loads technical limit, attachments, recall, and saves draft")
    void productionSetup_GetAndSave() {
        authenticate(5L, "lablead");
        RxOrder o = order(1L, "RECEIVED");
        o.setSetupDraft("{\"stageIds\":[1,2,3,5]}");
        OrderItem oi = item(10L, o, new BigDecimal("4.00"));

        when(orderQueryService.getOrderDetail(1L)).thenReturn(o);
        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.empty());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());
        when(technicalLimitRepository.findApplicable(1L, 1L, 1L))
                .thenReturn(List.of(TechnicalLimit.builder().mcomp(new BigDecimal("8.00")).build()));
        when(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(1L))
                .thenReturn(List.of(Attachment.builder().id(1L).fileName("rx.png").mimeType("image/png").fileSize(70).build()));
        when(employeeRepository.findByUserId(5L)).thenReturn(Optional.of(Employee.builder().fullName("Lab Lead").build()));

        SaveProductionSetupRequest req = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder().itemId(10L).jobNumber("J-1").blankId(1L).build()))
                .build();

        ProductionSetupResponse resp = service.saveProductionSetup(1L, req, 5L);
        assertThat(resp.getOrderCode()).isEqualTo("ORD-1");
        assertThat(resp.getItems().get(0).getTechnicalLimit()).isEqualTo(8.0);
        assertThat(resp.getItems().get(0).isUltraThin()).isTrue();
        assertThat(resp.getPhotos()).hasSize(1);
        verify(orderOperationService).setOrderStages(1L, List.of(1L, 2L, 3L, 5L), 5L);

        // Lock error when pending recall exists
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.of(RecallRequest.builder().status(RecallRequestStatus.PENDING).build()));
        assertThatThrownBy(() -> service.saveProductionSetup(1L, req, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.SETUP_LOCKED);
    }

    // --- releaseToProduction ---

    @Test
    @DisplayName("UTC005 releaseToProduction: happy path releases normal and warranty orders")
    void releaseToProduction_NormalAndWarranty() {
        authenticate(5L, "lablead");
        RxOrder o = order(1L, "RECEIVED");
        OrderItem oi = item(10L, o, new BigDecimal("4.00"));
        Blank blank = Blank.builder().id(1L).blankCode("BLK-01").build();
        RxOrder origOrder = order(9L, "SUCCESS_DELIVERY");
        origOrder.setOrderStatus(OrderStatus.builder()
                .id(OrderStatusCode.SUCCESS_DELIVERY.getId()).code("SUCCESS_DELIVERY").build());
        OrderItem origItem = OrderItem.builder().id(9L).rxOrder(origOrder).build();
        WarrantyRequest wr = WarrantyRequest.builder().id(88L).orderItem(origItem)
                .warrantyResult(WarrantyResult.FREE).processingStatus(WarrantyProcessingStatus.APPROVED_FREE).build();
        o.setWarrantyRequest(wr);
        ProductionJob reusableJob = ProductionJob.builder().id(77L).jobNo("J-WAR-1").orderItem(origItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(true).approvedAt(LocalDateTime.now()).build();

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.empty());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(systemParameterRepository.findByParamKey("DIA_MAX"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("75").build()));
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L)).thenReturn(List.of(reusableJob));
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-WAR-1"))
                .thenReturn(Optional.of(reusableJob));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(blank));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(oi.getEyes());
        when(productionJobRepository.findByOrderItemIdAndJobActiveTrue(10L)).thenReturn(Optional.empty());
        when(productionJobService.approveAndCreateJob(eq(10L), eq("J-WAR-1"), eq(1L), eq(null), anyList(), eq(5L)))
                .thenReturn(ProductionJob.builder().id(200L).jobNo("J-WAR-1").build());
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(wr));
        when(userRepository.getReferenceById(5L)).thenReturn(User.builder().id(5L).build());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());

        SaveProductionSetupRequest req = SaveProductionSetupRequest.builder()
                .stageIds(List.of(5L, 1L, 3L, 2L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber(" j-war-1 ").blankId(1L).base(4.0).dia(72.0)
                        .diaSpecial(true).diaReason("Large frame").build()))
                .build();

        LabOrderSummaryResponse summary = service.releaseToProduction(1L, req, 5L);
        assertThat(summary.getId()).isEqualTo(1L);
        assertThat(wr.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.IN_PRODUCTION);
        assertThat(reusableJob.isJobActive()).isFalse();
        verify(orderStateMachineService).transition(1L, OrderStatusCode.READY_FOR_PRODUCTION, "Released to production", 5L);
    }

    @Test
    @DisplayName("UTC006 releaseToProduction: validates draft count, stages, jobNumber, blank, base reason, dia")
    void releaseToProduction_ValidationErrors() {
        RxOrder o = order(1L, "RECEIVED");
        OrderItem oi = item(10L, o, new BigDecimal("4.00"));
        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.empty());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi));

        // Draft count mismatch -> SETUP_INCOMPLETE
        assertThatThrownBy(() -> service.releaseToProduction(1L, SaveProductionSetupRequest.builder().build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.SETUP_INCOMPLETE);

        // Missing stages, blank jobNumber, invalid blank, missing base reason, invalid dia -> VALIDATION_FAILED
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(systemParameterRepository.findByParamKey("DIA_MAX"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("bad").build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of());

        SaveProductionSetupRequest invalidReq = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 99L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("").blankId(99L).base(6.0).dia(35.0).diaSpecial(true).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, invalidReq, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // Unknown itemId and too-long jobNumber
        SaveProductionSetupRequest badItemReq = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(999L).jobNumber("123456789012345678901").build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, badItemReq, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);
    }

    // --- recordWaitingBlank ---

    @Test
    @DisplayName("UTC007 recordWaitingBlank: handles RECEIVED transition, repeated WAITING_BLANK note, and invalid inputs")
    void recordWaitingBlank_Branches() {
        RxOrder wbOrder = order(1L, "WAITING_BLANK");
        User actor = User.builder().id(5L).build();
        LocalDate tomorrow = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(wbOrder));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(userRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());

        LabOrderSummaryResponse res = service.recordWaitingBlank(
                1L, WaitingBlankRequest.builder().expectedDate(tomorrow).note("  Delay 2 days  ").build(), 5L);
        assertThat(res.getExpectedBlankDate()).isEqualTo(tomorrow);
        verify(orderStatusHistoryRepository).save(any(OrderStatusHistory.class));

        // Past date -> VALIDATION_FAILED
        assertThatThrownBy(() -> service.recordWaitingBlank(
                1L, WaitingBlankRequest.builder().expectedDate(LocalDate.of(2020, 1, 1)).build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // Overlong note -> VALIDATION_FAILED
        assertThatThrownBy(() -> service.recordWaitingBlank(
                1L, WaitingBlankRequest.builder().expectedDate(tomorrow).note("a".repeat(256)).build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // Order on hold -> ORDER_STATE_CHANGED
        wbOrder.setHoldCredit(true);
        assertThatThrownBy(() -> service.recordWaitingBlank(
                1L, WaitingBlankRequest.builder().expectedDate(tomorrow).build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_STATE_CHANGED);
    }

    // --- cancelOrder ---

    @Test
    @DisplayName("UTC008 cancelOrder: releases warranty claim and validates cancellable status / blank reason")
    void cancelOrder_WarrantyAndErrors() {
        RxOrder o = order(1L, "RECEIVED");
        WarrantyRequest wr = WarrantyRequest.builder().id(88L)
                .warrantyResult(WarrantyResult.CHARGEABLE).processingStatus(WarrantyProcessingStatus.IN_PRODUCTION).build();
        o.setWarrantyRequest(wr);

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(productionJobRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(wr));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());

        service.cancelOrder(1L, CancelOrderRequest.builder().reason("Customer cancelled").build(), 5L);
        assertThat(wr.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CHARGEABLE);

        // -BH order in IN_PROCESS cannot be cancelled
        o.setOrderStatus(OrderStatus.builder().code("IN_PROCESS").build());
        assertThatThrownBy(() -> service.cancelOrder(1L, CancelOrderRequest.builder().reason("Reason").build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_STATE_CHANGED);

        // Blank reason -> VALIDATION_FAILED
        o.setWarrantyRequest(null);
        assertThatThrownBy(() -> service.cancelOrder(1L, CancelOrderRequest.builder().reason("   ").build(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);
    }

    // --- readyToDelivery ---

    @Test
    @DisplayName("UTC009 readyToDelivery: validates order status and active jobs before marking ready")
    void readyToDelivery_ValidationErrors() {
        RxOrder o = order(1L, "RECEIVED");
        when(orderQueryService.getOrderDetail(1L)).thenReturn(o);
        when(productionJobRepository.findByRxOrderId(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.readyToDelivery(1L, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);

        o.setOrderStatus(OrderStatus.builder().code("IN_PROCESS").build());
        assertThatThrownBy(() -> service.readyToDelivery(1L, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    // --- getReasonCategories & getCannotProduceReports ---

    @Test
    @DisplayName("UTC010 getReasonCategories: returns ordered reason categories")
    void getReasonCategories_ReturnsList() {
        ReasonCategory rc = ReasonCategory.builder().id(1L).name("Vượt ngưỡng kỹ thuật").build();
        when(reasonCategoryRepository.findAllByOrderByIdAsc()).thenReturn(List.of(rc));
        assertThat(service.getReasonCategories()).containsExactly(rc);
    }

    @Test
    @DisplayName("UTC011 getCannotProduceReports: maps cannot-produce reports for order")
    void getCannotProduceReports_ReturnsList() {
        RxOrder o = order(1L, "RECEIVED");
        CannotProduceReport report = CannotProduceReport.builder()
                .id(1L).rxOrder(o).reasonCategory(ReasonCategory.builder().id(2L).name("No blank").build())
                .explanation("Missing 1.74 blank").createdBy(5L).createdAt(LocalDateTime.now()).build();
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of(report));

        List<CannotProduceReportResponse> list = service.getCannotProduceReports(1L);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getExplanation()).isEqualTo("Missing 1.74 blank");
    }

    // --- Additional coverage tests for LabOrderServiceImpl & LabOrderResponseMapper ---

    @Test
    @DisplayName("UTC012 getLabOrders & getLabOrderSummary: handles null/blank statusCodes, recalls, null actors and minimal entities")
    void getLabOrdersAndSummary_NullActorsAndRecalls() {
        RxOrder o1 = RxOrder.builder().id(11L).orderCode("ORD-11")
                .expectedDate(LocalDate.of(2026, 12, 31))
                .orderStatus(OrderStatus.builder().code("RECEIVED").build()).build();
        User noIdUser = User.builder().username("anon").build();
        User noNameUser = User.builder().id(7L).username(null).build();

        when(productionJobRepository.searchLabOrdersDueAsc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(o1)));
        when(productionJobRepository.countOrderItemsByRxOrderIdIn(List.of(11L))).thenReturn(List.of());
        when(productionJobRepository.findCannotProduceByRxOrderIdIn(List.of(11L))).thenReturn(List.of(
                CannotProduceReport.builder().id(1L).rxOrder(o1).createdBy(null).explanation("Too thick").build()));
        when(productionJobRepository.findRecallsByRxOrderIdIn(List.of(11L))).thenReturn(List.of(
                RecallRequest.builder().id(1L).rxOrder(o1).status(RecallRequestStatus.DECLINED).build(),
                RecallRequest.builder().id(2L).rxOrder(o1).status(RecallRequestStatus.PENDING).build()));
        when(productionJobRepository.findStatusHistoriesByRxOrderIdIn(List.of(11L))).thenReturn(List.of(
                OrderStatusHistory.builder().id(1L).rxOrder(o1).changedBy(null).build(),
                OrderStatusHistory.builder().id(2L).rxOrder(o1).changedBy(noIdUser).build()));

        Page<LabOrderSummaryResponse> page = service.getLabOrders(
                null, java.util.Arrays.asList(null, "  ", "RECEIVED"), null, PageRequest.of(0, 10));
        assertThat(page.getContent()).singleElement().satisfies(s -> {
            assertThat(s.getRecallStatus()).isEqualTo("PENDING");
            assertThat(s.getCannotProduce().getReportedBy()).isEqualTo("Lab Leader");
        });

        // Direct getLabOrderSummary with recalls, cannot-produce, and direct user/employee lookup fallbacks
        RxOrder cancelledOrder = order(12L, "CANCELLED");
        cancelledOrder.setCloseReason("No stock");
        when(rxOrderRepository.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(cancelledOrder));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(12L)).thenReturn(List.of());
        when(cannotProduceReportRepository.findByRxOrderId(12L)).thenReturn(List.of(
                CannotProduceReport.builder().id(2L).rxOrder(cancelledOrder).createdBy(null).explanation("N/A").build()));
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(12L)).thenReturn(List.of(
                RecallRequest.builder().id(3L).rxOrder(cancelledOrder).status(RecallRequestStatus.DECLINED).build(),
                RecallRequest.builder().id(4L).rxOrder(cancelledOrder).status(RecallRequestStatus.PENDING).build()));
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(12L)).thenReturn(List.of(
                OrderStatusHistory.builder().id(10L).rxOrder(cancelledOrder)
                        .toStatus(OrderStatus.builder().code("CANCELLED").build())
                        .changedBy(noNameUser).build()));
        when(employeeRepository.findByUserId(7L)).thenReturn(Optional.of(Employee.builder().fullName("  ").build()));

        LabOrderSummaryResponse directSummary = service.getLabOrderSummary(12L);
        assertThat(directSummary.getRecallStatus()).isEqualTo("PENDING");
        assertThat(directSummary.getCancellation().getCancelledBy()).isEqualTo("System");
        assertThat(directSummary.getCancellation().getReason()).isEqualTo("No stock");
    }

    @Test
    @DisplayName("UTC013 getPackingOrder & getPackingOrders: succeeds on valid order and handles inactive/unfinished jobs")
    void packingOrders_ValidOrderAndUnfinishedRoutes() {
        RxOrder o = order(1L, "IN_PROCESS");
        OrderItem oi = OrderItem.builder().id(10L).rxOrder(o).build();
        ProductionJob activeJob = ProductionJob.builder().id(100L).jobNo("J-100").orderItem(oi).jobActive(true).build();
        ProductionJob inactiveJob = ProductionJob.builder().id(101L).jobNo("J-101").orderItem(oi).jobActive(false).build();
        JobLens lensPass = JobLens.builder().id(1L).productionJob(activeJob).lensStatus(LensStatus.PASS_2).build();
        JobLens lensWait = JobLens.builder().id(2L).productionJob(inactiveJob).lensStatus(LensStatus.IN_PRODUCTION).build();
        StageExecution unfinishedExec = StageExecution.builder().id(1L).productionJob(activeJob).seq(1)
                .status(StageExecutionStatus.IN_PROCESS).build();

        when(rxOrderRepository.findById(1L)).thenReturn(Optional.of(o));
        when(productionJobRepository.findByRxOrderIdIn(List.of(1L))).thenReturn(List.of(activeJob, inactiveJob));
        when(jobLensRepository.findByProductionJobIdIn(List.of(100L, 101L))).thenReturn(List.of(lensPass, lensWait));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(100L)))
                .thenReturn(List.of(unfinishedExec));

        PackingOrderResponse packing = service.getPackingOrder(1L);
        assertThat(packing.isCanMarkReady()).isFalse();
        assertThat(packing.getJobCount()).isEqualTo(1);
        assertThat(packing.getFinishedJobCount()).isZero();
        assertThat(packing.getPendingLenses()).hasSize(2);

        // Empty jobs case -> allJobIds.isEmpty() & activeJobIds.isEmpty()
        when(productionJobRepository.findByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        PackingOrderResponse emptyPacking = service.getPackingOrder(1L);
        assertThat(emptyPacking.getJobCount()).isZero();
        assertThat(emptyPacking.isCanMarkReady()).isFalse();
    }

    @Test
    @DisplayName("UTC014 getProductionSetup & saveProductionSetup: handles pending recall, malformed draft JSON, minimal item, and null request")
    void productionSetup_MinimalAndMalformedDraft() {
        RxOrder o = order(1L, "RECEIVED");
        o.setSetupDraft("{invalid-json");
        LensProduct minimalLp = LensProduct.builder().id(20L).nameDaisy("Basic").build();
        OrderEye eyeEmpty = OrderEye.builder().id(1L).build();
        OrderItem minimalItem = OrderItem.builder().id(10L).rxOrder(o).lensProduct(minimalLp).quantity(1).build();

        when(orderQueryService.getOrderDetail(1L)).thenReturn(o);
        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(minimalItem));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of(eyeEmpty));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.of(RecallRequest.builder()
                        .status(RecallRequestStatus.PENDING).reason("Wrong RX")
                        .requestedAt(LocalDateTime.now()).build()));
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());
        when(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(1L)).thenReturn(List.of());

        ProductionSetupResponse setup = service.getProductionSetup(1L);
        assertThat(setup.getRecall()).isNotNull();
        assertThat(setup.getRecall().getReason()).isEqualTo("Wrong RX");
        assertThat(setup.getDraft()).isNull();
        assertThat(setup.getItems().get(0).getLensType()).isEqualTo("Single Vision");
        assertThat(setup.getItems().get(0).getFrameSize()).isNull();

        // saveProductionSetup with null request (no stages, empty items)
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.empty());
        ProductionSetupResponse savedNull = service.saveProductionSetup(1L, null, 5L);
        assertThat(savedNull.getOrderId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("UTC015 releaseToProduction: validates >20 char jobNo, duplicate jobNo in order, expired warranty jobNo, and non-reusable conflict")
    void releaseToProduction_JobNumberValidationAndWarrantyConflicts() {
        RxOrder o = order(1L, "RECEIVED");
        OrderItem oi1 = item(10L, o, new BigDecimal("4.00"));
        OrderItem oi2 = item(11L, o, new BigDecimal("4.00"));
        Blank blank = Blank.builder().id(1L).blankCode("BLK-01").build();

        RxOrder origOrder = order(9L, "IN_PROCESS");
        OrderItem origItem = OrderItem.builder().id(9L).rxOrder(origOrder).build();
        WarrantyRequest wr = WarrantyRequest.builder().id(88L).orderItem(origItem)
                .warrantyResult(WarrantyResult.FREE).processingStatus(WarrantyProcessingStatus.APPROVED_FREE).build();
        o.setWarrantyRequest(wr);
        ProductionJob expiredLineageJob = ProductionJob.builder().id(77L).jobNo("J-OLD").orderItem(origItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(true)
                .approvedAt(LocalDateTime.now().minusDays(30)).build();

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi1, oi2));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(blank));
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L)).thenReturn(List.of(expiredLineageJob));

        // 1) >20 char jobNo + expired warranty jobNo in lineage -> VALIDATION_FAILED
        SaveProductionSetupRequest req1 = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(
                        ProductionSetupItemDraftRequest.builder().itemId(10L).jobNumber("123456789012345678901").blankId(1L).build(),
                        ProductionSetupItemDraftRequest.builder().itemId(11L).jobNumber("J-OLD").blankId(1L).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, req1, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // 2) Duplicate jobNo within same order -> JOB_NUMBER_IN_USE
        SaveProductionSetupRequest dupInOrder = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(
                        ProductionSetupItemDraftRequest.builder().itemId(10L).jobNumber("J-SAME").blankId(1L).build(),
                        ProductionSetupItemDraftRequest.builder().itemId(11L).jobNumber("J-SAME").blankId(1L).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, dupInOrder, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_NUMBER_IN_USE);

        // 3) Warranty within reuse window, but open job is not reusable (status != COMPLETED) -> JOB_NUMBER_IN_USE
        expiredLineageJob.setApprovedAt(LocalDateTime.now());
        expiredLineageJob.setStatus(ProductionJobStatus.ACTIVE);
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-OLD"))
                .thenReturn(Optional.of(expiredLineageJob));
        SaveProductionSetupRequest nonReusable = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(
                        ProductionSetupItemDraftRequest.builder().itemId(10L).jobNumber("J-OLD").blankId(1L).build(),
                        ProductionSetupItemDraftRequest.builder().itemId(11L).jobNumber("J-NEW-2").blankId(1L).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, nonReusable, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_NUMBER_IN_USE);
    }

    @Test
    @DisplayName("UTC016 releaseToProduction: skips job creation if active job exists and rejects invalid claim state")
    void releaseToProduction_ExistingJobAndInvalidClaimState() {
        RxOrder o = order(1L, "RECEIVED");
        OrderItem oi = item(10L, o, new BigDecimal("4.00"));
        Blank blank = Blank.builder().id(1L).blankCode("BLK-01").build();
        RxOrder origOrder = order(9L, "SUCCESS_DELIVERY");
        origOrder.setOrderStatus(OrderStatus.builder().id(OrderStatusCode.SUCCESS_DELIVERY.getId()).build());
        OrderItem origItem = OrderItem.builder().id(9L).rxOrder(origOrder).build();
        WarrantyRequest closedClaim = WarrantyRequest.builder().id(88L).orderItem(origItem)
                .processingStatus(WarrantyProcessingStatus.CLOSED).build();
        o.setWarrantyRequest(closedClaim);

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(blank));
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L)).thenReturn(List.of());
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-OK")).thenReturn(Optional.empty());
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(oi.getEyes());
        when(productionJobRepository.findByOrderItemIdAndJobActiveTrue(10L))
                .thenReturn(Optional.of(ProductionJob.builder().id(500L).build()));
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(closedClaim));

        SaveProductionSetupRequest req = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("J-OK").blankId(1L).build()))
                .build();

        assertThatThrownBy(() -> service.releaseToProduction(1L, req, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC017 cancelOrder: stops active/finished executions, skips stopped jobs, and handles FREE/CLOSED warranty claims")
    void cancelOrder_StoppedJobsAndFreeOrClosedClaim() {
        RxOrder o = order(1L, "RECEIVED");
        WarrantyRequest freeClaim = WarrantyRequest.builder().id(88L)
                .warrantyResult(WarrantyResult.FREE).processingStatus(WarrantyProcessingStatus.IN_PRODUCTION).build();
        o.setWarrantyRequest(freeClaim);

        ProductionJob activeJob = ProductionJob.builder().id(10L).jobActive(true).status(ProductionJobStatus.ACTIVE).build();
        ProductionJob stoppedJob = ProductionJob.builder().id(11L).jobActive(false).status(ProductionJobStatus.STOPPED).build();
        StageExecution running = StageExecution.builder().id(1L).status(StageExecutionStatus.IN_PROCESS).build();
        StageExecution finished = StageExecution.builder().id(2L).status(StageExecutionStatus.FINISHED).build();

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(productionJobRepository.findByRxOrderId(1L)).thenReturn(List.of(activeJob, stoppedJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(running, finished));
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(freeClaim));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());

        service.cancelOrder(1L, CancelOrderRequest.builder().reason("Free warranty cancel").build(), 5L);
        assertThat(freeClaim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.APPROVED_FREE);
        assertThat(running.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);

        // Already CLOSED claim -> early return without changing status
        freeClaim.setProcessingStatus(WarrantyProcessingStatus.CLOSED);
        service.cancelOrder(1L, CancelOrderRequest.builder().reason("Closed claim cancel").build(), 5L);
        assertThat(freeClaim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CLOSED);
    }

    @Test
    @DisplayName("UTC018 readyToDelivery: transitions lenses/jobs and returns PackingOrderResponse on happy path")
    void readyToDelivery_HappyPath() {
        RxOrder o = order(1L, "IN_PROCESS");
        OrderItem oi = OrderItem.builder().id(10L).rxOrder(o).build();
        ProductionJob activeJob = ProductionJob.builder().id(100L).jobNo("J-1").orderItem(oi)
                .jobActive(true).status(ProductionJobStatus.ACTIVE).build();
        ProductionJob completedInactiveJob = ProductionJob.builder().id(101L).jobNo("J-0").orderItem(oi)
                .jobActive(false).status(ProductionJobStatus.COMPLETED).build();
        JobLens lensPass = JobLens.builder().id(1L).productionJob(activeJob).lensStatus(LensStatus.PASS_2).build();
        JobLens lensDelivered = JobLens.builder().id(2L).productionJob(activeJob).lensStatus(LensStatus.DELIVERED).build();
        JobLens lensCancelled = JobLens.builder().id(3L).productionJob(activeJob).lensStatus(LensStatus.CANCELLED).build();
        StageExecution finishedExec = StageExecution.builder().id(1L).productionJob(activeJob).seq(1)
                .status(StageExecutionStatus.FINISHED).build();

        when(orderQueryService.getOrderDetail(1L)).thenReturn(o);
        when(productionJobRepository.findByRxOrderId(1L)).thenReturn(List.of(activeJob, completedInactiveJob));
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of(lensPass, lensDelivered, lensCancelled));
        when(jobLensRepository.findByProductionJobId(101L)).thenReturn(List.of());
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(100L)).thenReturn(List.of(finishedExec));
        when(rxOrderRepository.findById(1L)).thenReturn(Optional.of(o));
        when(productionJobRepository.findByRxOrderIdIn(List.of(1L))).thenReturn(List.of(activeJob));
        when(jobLensRepository.findByProductionJobIdIn(List.of(100L))).thenReturn(List.of(lensPass));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(100L)))
                .thenReturn(List.of(finishedExec));

        PackingOrderResponse resp = service.readyToDelivery(1L, 5L);
        assertThat(resp.getOrderCode()).isEqualTo("ORD-1");
        assertThat(lensPass.getLensStatus()).isEqualTo(LensStatus.READY_TO_DELIVERY);
        assertThat(lensDelivered.getLensStatus()).isEqualTo(LensStatus.DELIVERED);
        assertThat(activeJob.getStatus()).isEqualTo(ProductionJobStatus.COMPLETED);
        verify(orderStateMachineService).transition(1L, OrderStatusCode.READY_TO_DELIVERY,
                "Packing completed, ready for delivery", 5L);
    }

    @Test
    @DisplayName("UTC019 releaseToProduction: covers expired warranty reuse, remake-chain reuse, null draft fields, and CHARGEABLE claim")
    void releaseToProduction_RemainingWarrantyAndNullBranches() {
        RxOrder o = order(1L, "RECEIVED");
        OrderItem oiNoLens = OrderItem.builder().id(10L).rxOrder(o).lensProduct(null).eyes(null).build();
        RxOrder origOrder = order(9L, "SUCCESS_DELIVERY");
        origOrder.setOrderStatus(OrderStatus.builder()
                .id(OrderStatusCode.SUCCESS_DELIVERY.getId()).code("SUCCESS_DELIVERY").build());
        OrderItem origItem = OrderItem.builder().id(9L).rxOrder(origOrder).build();
        WarrantyRequest wr = WarrantyRequest.builder().id(88L).orderItem(origItem)
                .warrantyResult(WarrantyResult.CHARGEABLE).processingStatus(WarrantyProcessingStatus.CHARGEABLE).build();
        o.setWarrantyRequest(wr);

        // 1) Expired warranty (> REUSE_DAYS): reusing J-OLD fails with VALIDATION_FAILED
        ProductionJob veryOldJob = ProductionJob.builder().id(77L).jobNo("J-OLD").orderItem(origItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(true)
                .approvedAt(LocalDateTime.now().minusDays(120)).build();

        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oiNoLens));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L)).thenReturn(List.of(veryOldJob));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());

        SaveProductionSetupRequest expiredReq = SaveProductionSetupRequest.builder()
                .stageIds(null)
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("J-OLD").blankId(1L).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, expiredReq, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // 2) Draft with null itemId & null jobNumber
        SaveProductionSetupRequest nullDraftFields = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder().itemId(null).jobNumber(null).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, nullDraftFields, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.VALIDATION_FAILED);

        // 3) Reusable job coming from a previous warranty remake order (jobOrder.getWarrantyRequest() != null)
        RxOrder prevRemakeOrder = order(15L, "SUCCESS_DELIVERY");
        prevRemakeOrder.setOrderStatus(OrderStatus.builder()
                .id(OrderStatusCode.SUCCESS_DELIVERY.getId()).code("SUCCESS_DELIVERY").build());
        prevRemakeOrder.setWarrantyRequest(wr);
        OrderItem prevRemakeItem = OrderItem.builder().id(15L).rxOrder(prevRemakeOrder).build();
        ProductionJob origJobOf9 = ProductionJob.builder().id(77L).jobNo("J-ORIG").orderItem(origItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(false).approvedAt(LocalDateTime.now()).build();
        ProductionJob reusableRemakeJob = ProductionJob.builder().id(78L).jobNo("J-REM").orderItem(prevRemakeItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(true).approvedAt(LocalDateTime.now()).build();
        OrderItem oiWithLens = item(10L, o, new BigDecimal("4.00"));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oiWithLens));
        when(blankRepository.findCompatibleBlanks(10L))
                .thenReturn(List.of(Blank.builder().id(1L).blankCode("BLK-01").build()));
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L))
                .thenReturn(List.of(reusableRemakeJob, origJobOf9));
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-REM"))
                .thenReturn(Optional.of(reusableRemakeJob));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(oiWithLens.getEyes());
        when(productionJobRepository.findByOrderItemIdAndJobActiveTrue(10L))
                .thenReturn(Optional.of(ProductionJob.builder().id(500L).build()));
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(wr));
        when(userRepository.getReferenceById(5L)).thenReturn(User.builder().id(5L).build());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());

        SaveProductionSetupRequest remakeReuseReq = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("J-REM").blankId(1L).build()))
                .build();
        LabOrderSummaryResponse released = service.releaseToProduction(1L, remakeReuseReq, 5L);
        assertThat(released.getId()).isEqualTo(1L);
        assertThat(wr.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.IN_PRODUCTION);
    }

    @Test
    @DisplayName("UTC020 LabOrderServiceImpl: covers remaining sort, summary, actor cache, cancel, and readyToDelivery edge branches")
    void remainingEdgeBranches() {
        // 1) getLabOrders with dueDate ASC, blank employee/user fields, and declined recall
        RxOrder o1 = order(1L, "RECEIVED");
        User u8 = User.builder().id(8L).username(null).build();
        User u9 = User.builder().id(9L).username(null).build();
        when(productionJobRepository.searchLabOrdersDueAsc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(o1)));
        when(productionJobRepository.countOrderItemsByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        when(productionJobRepository.findCannotProduceByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        when(productionJobRepository.findRecallsByRxOrderIdIn(List.of(1L))).thenReturn(List.of(
                RecallRequest.builder().id(1L).rxOrder(o1).status(RecallRequestStatus.DECLINED).build()));
        when(productionJobRepository.findStatusHistoriesByRxOrderIdIn(List.of(1L))).thenReturn(List.of(
                OrderStatusHistory.builder().id(1L).rxOrder(o1).changedBy(u8).build(),
                OrderStatusHistory.builder().id(2L).rxOrder(o1).changedBy(u9).build()));
        when(productionJobRepository.findEmployeesByUserIdIn(anyCollection())).thenReturn(List.of(
                Employee.builder().id(1L).user(null).fullName("NoUser").build(),
                Employee.builder().id(2L).user(u8).fullName("   ").build()));
        when(productionJobRepository.findUsersByIdIn(anyCollection())).thenReturn(List.of(u9));

        Page<LabOrderSummaryResponse> dueAsc = service.getLabOrders(
                null, null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "dueDate")));
        assertThat(dueAsc.getContent()).singleElement().satisfies(s ->
                assertThat(s.getRecallStatus()).isEqualTo("DECLINED"));

        // 2) getLabOrderSummary with DECLINED recall only, direct actor with null changedBy, and null design/mcomp
        RxOrder o2 = order(2L, "CANCELLED");
        when(rxOrderRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(o2));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(2L)).thenReturn(List.of());
        when(cannotProduceReportRepository.findByRxOrderId(2L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(2L)).thenReturn(List.of(
                RecallRequest.builder().id(1L).rxOrder(o2).status(RecallRequestStatus.DECLINED).build()));
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(2L)).thenReturn(List.of(
                OrderStatusHistory.builder().id(1L).rxOrder(o2)
                        .toStatus(OrderStatus.builder().code("CANCELLED").build())
                        .changedBy(null).build()));
        LabOrderSummaryResponse sum2 = service.getLabOrderSummary(2L);
        assertThat(sum2.getRecallStatus()).isEqualTo("DECLINED");
        assertThat(sum2.getCancellation().getCancelledBy()).isEqualTo("System");

        // 3) getProductionSetup with null lensDesign & null mcomp TechnicalLimit
        OrderItem itemNoDesign = item(30L, o2, new BigDecimal("4.00"));
        itemNoDesign.getLensProduct().setLensDesign(null);
        when(orderQueryService.getOrderDetail(2L)).thenReturn(o2);
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(2L)).thenReturn(List.of(itemNoDesign));
        when(technicalLimitRepository.findApplicable(1L, 1L, null))
                .thenReturn(List.of(TechnicalLimit.builder().mcomp(null).build()));
        when(recallRequestRepository.findByRxOrderIdAndStatus(2L, RecallRequestStatus.PENDING))
                .thenReturn(Optional.empty());
        when(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(2L)).thenReturn(List.of());
        ProductionSetupResponse setup2 = service.getProductionSetup(2L);
        assertThat(setup2.getItems().get(0).getTechnicalLimit()).isNull();

        // 4) cancelOrder with REJECTED warranty claim & CannotProduceReport blocking setup edit
        WarrantyRequest rejectedClaim = WarrantyRequest.builder().id(99L)
                .processingStatus(WarrantyProcessingStatus.REJECTED).build();
        o2.setOrderStatus(OrderStatus.builder().code("RECEIVED").build());
        o2.setWarrantyRequest(rejectedClaim);
        when(cannotProduceReportRepository.findByRxOrderId(2L)).thenReturn(List.of(
                CannotProduceReport.builder().id(1L).rxOrder(o2).build()));
        assertThatThrownBy(() -> service.saveProductionSetup(2L, null, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_STATE_CHANGED);

        when(cannotProduceReportRepository.findByRxOrderId(2L)).thenReturn(List.of());
        when(productionJobRepository.findByRxOrderId(2L)).thenReturn(List.of());
        when(warrantyRequestRepository.findByIdForUpdate(99L)).thenReturn(Optional.of(rejectedClaim));
        service.cancelOrder(2L, CancelOrderRequest.builder().reason("Cancel rejected claim").build(), 5L);
        assertThat(rejectedClaim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.REJECTED);

        // 5) readyToDelivery when active job is already COMPLETED
        RxOrder o3 = order(3L, "IN_PROCESS");
        OrderItem oi3 = OrderItem.builder().id(33L).rxOrder(o3).build();
        ProductionJob alreadyDoneJob = ProductionJob.builder().id(300L).jobNo("J-300").orderItem(oi3)
                .jobActive(true).status(ProductionJobStatus.COMPLETED).build();
        JobLens deliveredLens = JobLens.builder().id(3L).productionJob(alreadyDoneJob).lensStatus(LensStatus.DELIVERED).build();
        StageExecution finishedExec = StageExecution.builder().id(3L).productionJob(alreadyDoneJob).seq(1)
                .status(StageExecutionStatus.FINISHED).build();
        when(orderQueryService.getOrderDetail(3L)).thenReturn(o3);
        when(productionJobRepository.findByRxOrderId(3L)).thenReturn(List.of(alreadyDoneJob));
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(deliveredLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(List.of(finishedExec));
        when(rxOrderRepository.findById(3L)).thenReturn(Optional.of(o3));
        when(productionJobRepository.findByRxOrderIdIn(List.of(3L))).thenReturn(List.of(alreadyDoneJob));
        when(jobLensRepository.findByProductionJobIdIn(List.of(300L))).thenReturn(List.of(deliveredLens));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(300L)))
                .thenReturn(List.of(finishedExec));
        assertThat(service.readyToDelivery(3L, 5L).getFinishedJobCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("UTC021 LabOrderServiceImpl: pushes remaining null/empty-collection/reusable-job checks past 95% branch coverage")
    void pushPast95BranchCoverage() {
        // 1) saveProductionSetup with non-null request having null stageIds & null items
        RxOrder o = order(1L, "RECEIVED");
        o.setSetupDraft("   ");
        OrderItem emptyEyesItem = OrderItem.builder().id(10L).rxOrder(o)
                .lensProduct(LensProduct.builder().id(5L).lensType(null).refractiveIndex(null).build())
                .eyes(List.of()).build();
        when(rxOrderRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(o));
        when(cannotProduceReportRepository.findByRxOrderId(1L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(orderQueryService.getOrderDetail(1L)).thenReturn(o);
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(emptyEyesItem));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(1L)).thenReturn(List.of());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of());
        when(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(1L)).thenReturn(List.of());

        ProductionSetupResponse blankDraftSetup = service.getProductionSetup(1L);
        assertThat(blankDraftSetup.getDraft()).isNull();

        ProductionSetupResponse setup = service.saveProductionSetup(
                1L, SaveProductionSetupRequest.builder().stageIds(null).items(null).build(), 5L);
        assertThat(setup.getDraft()).isNotNull();

        // 2) getLabOrders with empty statusCodes list + all actors resolved via Employee (missing.isEmpty())
        User u5 = User.builder().id(5L).username("lab5").build();
        when(productionJobRepository.searchLabOrdersDueAsc(anyCollection(), eq(null), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(o)));
        when(productionJobRepository.countOrderItemsByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        when(productionJobRepository.findCannotProduceByRxOrderIdIn(List.of(1L))).thenReturn(List.of(
                CannotProduceReport.builder().id(1L).rxOrder(o).createdBy(5L).explanation("E").build()));
        when(productionJobRepository.findRecallsByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        when(productionJobRepository.findStatusHistoriesByRxOrderIdIn(List.of(1L))).thenReturn(List.of());
        when(productionJobRepository.findEmployeesByUserIdIn(anyCollection())).thenReturn(List.of(
                Employee.builder().id(1L).user(u5).fullName(null).build(),
                Employee.builder().id(2L).user(u5).fullName("Lab Lead 5").build()));
        assertThat(service.getLabOrders(null, List.of(), null, PageRequest.of(0, 10)).getContent()).hasSize(1);

        // 3) recordWaitingBlank when orderStatus == null -> ORDER_STATE_CHANGED; and RECEIVED -> transitions
        RxOrder nullStatusOrder = RxOrder.builder().id(2L).orderStatus(null).build();
        when(rxOrderRepository.findByIdAndDeletedFalse(2L)).thenReturn(Optional.of(nullStatusOrder));
        when(cannotProduceReportRepository.findByRxOrderId(2L)).thenReturn(List.of());
        assertThatThrownBy(() -> service.recordWaitingBlank(2L, new WaitingBlankRequest(), 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_STATE_CHANGED);

        assertThatThrownBy(() -> service.releaseToProduction(1L, null, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.SETUP_INCOMPLETE);

        service.recordWaitingBlank(1L, WaitingBlankRequest.builder()
                .expectedDate(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2)).build(), 5L);

        o.setOrderStatus(OrderStatus.builder().code("CANCELLED").build());
        when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(1L)).thenReturn(List.of(
                OrderStatusHistory.builder().id(99L).rxOrder(o)
                        .toStatus(OrderStatus.builder().code("CANCELLED").build())
                        .changedBy(User.builder().username("anon").build()).build()));
        assertThat(service.getLabOrderSummary(1L).getCancellation().getCancelledBy()).isEqualTo("anon");
        o.setOrderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build());

        // 4) cancelOrder with jobActive == false but status == ACTIVE
        ProductionJob halfActiveJob = ProductionJob.builder().id(90L).jobActive(false).status(ProductionJobStatus.ACTIVE).build();
        when(recallRequestRepository.findByRxOrderIdAndStatus(1L, RecallRequestStatus.PENDING)).thenReturn(Optional.empty());
        when(productionJobRepository.findByRxOrderId(1L)).thenReturn(List.of(halfActiveJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(90L)).thenReturn(List.of());
        service.cancelOrder(1L, CancelOrderRequest.builder().reason("Stop half-active").build(), 5L);
        assertThat(halfActiveJob.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);

        // 5) releaseToProduction: lineage job with null jobNo, non-reusable COMPLETED job on wrong order status, and IN_PRODUCTION claim
        RxOrder origOrder = order(9L, "IN_PROCESS");
        origOrder.setOrderStatus(OrderStatus.builder().id(7L).code("IN_PROCESS").build());
        OrderItem origItem = OrderItem.builder().id(9L).rxOrder(origOrder).build();
        WarrantyRequest inProdClaim = WarrantyRequest.builder().id(88L).orderItem(origItem)
                .processingStatus(WarrantyProcessingStatus.IN_PRODUCTION).build();
        o.setOrderStatus(OrderStatus.builder().id(4L).code("RECEIVED").build());
        o.setWarrantyRequest(inProdClaim);

        OrderItem oi = item(10L, o, new BigDecimal("4.00"));
        oi.setEyes(List.of());
        ProductionJob nullJobNo = ProductionJob.builder().id(70L).jobNo(null).orderItem(origItem)
                .approvedAt(LocalDateTime.now()).build();
        ProductionJob wrongStatusJob = ProductionJob.builder().id(71L).jobNo("J-WRONG-ST").orderItem(origItem)
                .status(ProductionJobStatus.COMPLETED).jobActive(true).approvedAt(LocalDateTime.now()).build();

        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(1L)).thenReturn(List.of(oi));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(defaultStages());
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(Blank.builder().id(1L).blankCode("B1").build()));
        when(productionJobRepository.findLineageJobsByOriginalOrderItemId(9L)).thenReturn(List.of(nullJobNo, wrongStatusJob));
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-WRONG-ST"))
                .thenReturn(Optional.of(wrongStatusJob));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());

        SaveProductionSetupRequest conflictReq = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("J-WRONG-ST").blankId(1L).build()))
                .build();
        assertThatThrownBy(() -> service.releaseToProduction(1L, conflictReq, 5L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_NUMBER_IN_USE);

        // Now release cleanly with IN_PRODUCTION claim
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-CLEAN")).thenReturn(Optional.empty());
        when(productionJobRepository.findByOrderItemIdAndJobActiveTrue(10L)).thenReturn(Optional.empty());
        when(productionJobService.approveAndCreateJob(eq(10L), eq("J-CLEAN"), eq(1L), eq(null), anyList(), eq(5L)))
                .thenReturn(ProductionJob.builder().id(200L).jobNo("J-CLEAN").build());
        when(warrantyRequestRepository.findByIdForUpdate(88L)).thenReturn(Optional.of(inProdClaim));
        when(userRepository.getReferenceById(5L)).thenReturn(u5);

        SaveProductionSetupRequest cleanReq = SaveProductionSetupRequest.builder()
                .stageIds(List.of(1L, 2L, 3L, 5L))
                .items(List.of(ProductionSetupItemDraftRequest.builder()
                        .itemId(10L).jobNumber("J-CLEAN").blankId(1L).build()))
                .build();
        assertThat(service.releaseToProduction(1L, cleanReq, 5L).getId()).isEqualTo(1L);
    }
}
