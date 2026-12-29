package vn.ipoms.service.warranty;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyRequest;
import vn.ipoms.dto.request.warranty.DeclineChargeableWarrantyRequest;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.dto.request.warranty.UpdateWarrantyRequest;
import vn.ipoms.dto.request.warranty.WarrantyRequestFilter;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.warranty.impl.WarrantyRequestServiceImpl;
import vn.ipoms.util.DateTimeUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of WarrantyRequestServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class WarrantyRequestServiceImplTest {

    private static final Long REQUEST_ID = 50L;
    private static final Long ORDER_ID = 100L;
    private static final Long ITEM_ID = 11L;
    private static final Long DEALER_ID = 7L;
    private static final Long BRANCH_ID = 9L;
    private static final Long CS_ID = 20L;
    private static final Long QC_ID = 25L;
    private static final Long SALES_ID = 5L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 9, 0);
    private static final LocalDateTime DELIVERED_AT = LocalDateTime.of(2026, 11, 20, 10, 0);

    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private EntityManager entityManager;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private DefectGroupRepository defectGroupRepository;
    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private RxOrderStageRepository rxOrderStageRepository;
    @Mock private OrderEyeRepository orderEyeRepository;
    @Mock private BlankRepository blankRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private FileStorageService fileStorageService;
    @Mock private EmailService emailService;
    @Mock private RxOrderService rxOrderService;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private LabOrderService labOrderService;

    @InjectMocks private WarrantyRequestServiceImpl service;

    private RxOrder order;
    private OrderItem item;
    private WarrantyRequest claim;
    private DefectGroup coating;
    private MockedStatic<DateTimeUtils> clock;

    @BeforeEach
    void setUp() {
        clock = Mockito.mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);
        TransactionSynchronizationManager.initSynchronization();
        order = RxOrder.builder().id(ORDER_ID).orderCode("RX-100").orderStatus(status(OrderStatusCode.SUCCESS_DELIVERY))
                .dealer(Dealer.builder().id(DEALER_ID).name("Sao Mai Optical").build())
                .branch(Branch.builder().id(BRANCH_ID).name("Sao Mai Branch 1").build()).build();
        item = item(ITEM_ID, order, EyeSide.R, EyeSide.L);
        coating = DefectGroup.builder().id(1L).code("COATING").name("Coating").build();
        claim = WarrantyRequest.builder().id(REQUEST_ID).requestCode("WR-2612-001").orderItem(item).eye(WarrantyEye.R)
                .defectGroup(coating).description("Coating peels off").version(3)
                .requestedBy(User.builder().id(1L).username("dealer").build()).build();

        lenient().when(warrantyRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(claim));
        lenient().when(warrantyRequestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(claim));
        lenient().when(warrantyRequestRepository.findWithDetailsById(REQUEST_ID)).thenReturn(Optional.of(claim));
        lenient().when(warrantyRequestRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(warrantyRequestRepository.save(any())).thenAnswer(call -> {
            WarrantyRequest saved = call.getArgument(0);
            saved.setId(REQUEST_ID);
            return saved;
        });
        lenient().when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.of(order));
        lenient().when(orderItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
        lenient().when(defectGroupRepository.findByCode("COATING")).thenReturn(Optional.of(coating));
        lenient().when(codeGeneratorService.generateWarrantyRequestCode()).thenReturn("WR-2612-001");
        lenient().when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(true);
        lenient().when(salesAssignmentRepository
                .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_ID)).thenReturn(true);
        lenient().when(userRepository.getReferenceById(anyLong()))
                .thenAnswer(call -> User.builder().id(call.getArgument(0)).username("user").build());
        lenient().when(fileStorageService.store(any(), anyString()))
                .thenAnswer(call -> call.getArgument(1) + "/stored.jpg");
    }

    @AfterEach
    void tearDown() {
        clock.close();
        TransactionSynchronizationManager.clearSynchronization();
        SecurityContextHolder.clearContext();
    }

    // ---------- submitClaim ----------

    @Test
    @DisplayName("UTC001 submitClaim: dealer sends a request for the right eye")
    void submitsARequest() {
        signInDealer();
        csRecipients("cs01@ipoms.vn");

        WarrantyRequestResponse response = service.submitClaim(newRequest(WarrantyEye.R, true), List.of(photo()));

        assertThat(response.getRequestCode()).isEqualTo("WR-2612-001");
        assertThat(response.getRequestStatus()).isEqualTo(WarrantyRequestStatus.SUBMITTED);
        assertThat(response.getOldLensStatus()).isEqualTo(OldLensStatus.WILL_BE_SENT);
        WarrantyRequest saved = savedRequest();
        assertThat(saved.getOrderItem()).isSameAs(item);
        assertThat(saved.getDescription()).isEqualTo("Coating peels off");
        assertThat(saved.getRequestedBy().getId()).isEqualTo(1L);
        Attachment file = savedFile();
        assertThat(file.getFileUrl()).isEqualTo("warranty-requests/50/stored.jpg");
        assertThat(file.getMimeType()).isEqualTo("image/jpeg");
        verifyNoInteractions(emailService);

        commit();

        verify(emailService).send(eq("cs01@ipoms.vn"), eq("Yêu cầu bảo hành mới WR-2612-001"), anyString(), eq(false));
        verify(fileStorageService, never()).delete(anyString());
    }

    @Test
    @DisplayName("UTC002 submitClaim: Sales sends a request for the left eye, old lens is not returned")
    void salesSubmitsForTheLeftEye() {
        signInSales();

        WarrantyRequestResponse response = service.submitClaim(newRequest(WarrantyEye.L, false), List.of(photo()));

        assertThat(response.getEye()).isEqualTo(WarrantyEye.L);
        assertThat(response.getOldLensStatus()).isEqualTo(OldLensStatus.NOT_SENT);
        verify(warrantyRequestRepository).findFirstByOrderItemIdAndRequestStatusAndEyeInOrderByIdAsc(
                ITEM_ID, WarrantyRequestStatus.SUBMITTED, List.of(WarrantyEye.L, WarrantyEye.BOTH));
    }

    @Test
    @DisplayName("UTC003 submitClaim: branch sends a request for both eyes")
    void branchSubmitsForBothEyes() {
        signInBranch();

        WarrantyRequestResponse response = service.submitClaim(newRequest(WarrantyEye.BOTH, false), List.of(photo()));

        assertThat(response.getDefectEyes()).containsExactly("R", "L");
        verify(warrantyRequestRepository).findFirstByOrderItemIdAndRequestStatusAndEyeInOrderByIdAsc(
                ITEM_ID, WarrantyRequestStatus.SUBMITTED, List.of(WarrantyEye.R, WarrantyEye.L, WarrantyEye.BOTH));
    }

    @Test
    @DisplayName("UTC004 submitClaim: e-mail to CS cannot be sent")
    void ignoresAMailError() {
        signInDealer();
        csRecipients("cs01@ipoms.vn", null, " ", "cs01@ipoms.vn", "cs02@ipoms.vn");
        doThrow(new IllegalStateException("smtp")).when(emailService)
                .send(eq("cs01@ipoms.vn"), anyString(), anyString(), eq(false));

        service.submitClaim(newRequest(WarrantyEye.R, true), List.of(photo()));
        commit();

        verify(emailService, times(2)).send(anyString(), anyString(), anyString(), eq(false));
        verify(emailService).send(eq("cs02@ipoms.vn"), anyString(), anyString(), eq(false));
    }

    @Test
    @DisplayName("UTC005 submitClaim: transaction is rolled back, stored files are removed")
    void removesTheFilesAfterARollback() {
        signInDealer();
        when(fileStorageService.store(any(), anyString())).thenReturn("first.jpg", "second.jpg");
        doThrow(new AppException(ErrorCode.FILE_STORAGE_ERROR)).when(fileStorageService).delete("first.jpg");

        service.submitClaim(newRequest(WarrantyEye.R, true), List.of(photo(), photo()));
        synchronizations().forEach(row -> row.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(fileStorageService).delete("first.jpg");
        verify(fileStorageService).delete("second.jpg");
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("UTC006 submitClaim: not signed in")
    void submittingNeedsAUser() {
        assertError(() -> service.submitClaim(newRequest(WarrantyEye.R, true), List.of(photo())),
                ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("UTC007 submitClaim: order does not exist")
    void submittingNeedsAnOrder() {
        signInDealer();
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.empty());

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC008 submitClaim: order of another dealer")
    void dealerCannotUseAnotherDealersOrder() {
        signIn(1L, 8L, null, "DEALER");

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC009 submitClaim: order of another branch")
    void branchCannotUseAnotherBranchsOrder() {
        signIn(2L, DEALER_ID, 10L, "BRANCH");

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC010 submitClaim: branch account of another dealer")
    void branchCannotUseAnotherDealersOrder() {
        signIn(2L, 8L, BRANCH_ID, "BRANCH");

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC011 submitClaim: branch account, order of the head office")
    void branchCannotUseAHeadOfficeOrder() {
        signInBranch();
        order.setBranch(null);

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC012 submitClaim: dealer of another Sales")
    void salesCannotUseAnotherSalesOrder() {
        signIn(6L, null, null, "SALES");

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC013 submitClaim: factory role")
    void factoryRolesCannotSubmit() {
        signInCs();

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC014 submitClaim: order is not delivered yet")
    void refusesAnUndeliveredOrder() {
        signInDealer();
        order.setOrderStatus(status(OrderStatusCode.ON_DELIVERING));

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.ORDER_NOT_DELIVERED);
    }

    @Test
    @DisplayName("UTC015 submitClaim: line of another order")
    void refusesALineOfAnotherOrder() {
        signInDealer();
        item.setRxOrder(RxOrder.builder().id(101L).build());

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC016 submitClaim: right eye is not in the line")
    void refusesAMissingRightEye() {
        signInDealer();
        when(orderItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item(ITEM_ID, order, EyeSide.L)));

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC017 submitClaim: left eye is not in the line")
    void refusesAMissingLeftEye() {
        signInDealer();
        when(orderItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item(ITEM_ID, order, EyeSide.R)));

        assertNotSubmitted(newRequest(WarrantyEye.L, true), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC018 submitClaim: request for the same eye is still open")
    void refusesASecondOpenRequest() {
        signInDealer();
        when(warrantyRequestRepository.findFirstByOrderItemIdAndRequestStatusAndEyeInOrderByIdAsc(
                ITEM_ID, WarrantyRequestStatus.SUBMITTED, List.of(WarrantyEye.R, WarrantyEye.BOTH)))
                .thenReturn(Optional.of(claim));

        AppException error = assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.WARRANTY_REQUEST_OPEN);

        assertThat(error.getArgs()).containsExactly("WR-2612-001");
    }

    @Test
    @DisplayName("UTC019 submitClaim: defect group is inactive")
    void refusesAnInactiveDefectGroup() {
        signInDealer();
        coating.setActive(false);

        assertNotSubmitted(newRequest(WarrantyEye.R, true), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC020 submitClaim: file list is null")
    void refusesNoFileList() {
        assertFilesRefused(null);
    }

    @Test
    @DisplayName("UTC021 submitClaim: no file")
    void refusesNoFile() {
        assertFilesRefused(List.of());
    }

    @Test
    @DisplayName("UTC022 submitClaim: one file is null")
    void refusesANullFile() {
        assertFilesRefused(Arrays.asList((MultipartFile) null));
    }

    @Test
    @DisplayName("UTC023 submitClaim: file is empty")
    void refusesAnEmptyFile() {
        assertFilesRefused(List.of(file("lens.jpg", "image/jpeg", 0)));
    }

    @Test
    @DisplayName("UTC024 submitClaim: file of exactly 2 MB")
    void acceptsTheLargestFile() {
        signInDealer();

        service.submitClaim(newRequest(WarrantyEye.R, true), List.of(file("lens.MP4", "video/mp4", 2_097_152)));

        assertThat(savedFile().getFileSize()).isEqualTo(2_097_152);
    }

    @Test
    @DisplayName("UTC025 submitClaim: file of 2 MB and 1 byte")
    void refusesATooLargeFile() {
        assertFilesRefused(List.of(file("lens.jpg", "image/jpeg", 2_097_153)));
    }

    @Test
    @DisplayName("UTC026 submitClaim: file without a name")
    void refusesAFileWithoutName() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(10L);

        assertFilesRefused(List.of(file));
    }

    @Test
    @DisplayName("UTC027 submitClaim: file name of 256 characters")
    void refusesATooLongFileName() {
        assertFilesRefused(List.of(file("a".repeat(252) + ".jpg", "image/jpeg", 10)));
    }

    @Test
    @DisplayName("UTC028 submitClaim: file name contains a slash")
    void refusesASlashInTheFileName() {
        assertFilesRefused(List.of(file("../lens.jpg", "image/jpeg", 10)));
    }

    @Test
    @DisplayName("UTC029 submitClaim: file name contains a backslash")
    void refusesABackslashInTheFileName() {
        assertFilesRefused(List.of(file("..\\lens.jpg", "image/jpeg", 10)));
    }

    @Test
    @DisplayName("UTC030 submitClaim: file name without an extension")
    void refusesAFileWithoutExtension() {
        assertFilesRefused(List.of(file("lens", "image/jpeg", 10)));
    }

    @Test
    @DisplayName("UTC031 submitClaim: unsupported file type")
    void refusesAnUnsupportedFile() {
        assertFilesRefused(List.of(file("lens.pdf", "application/pdf", 10)));
    }

    @Test
    @DisplayName("UTC032 submitClaim: content type does not match the extension")
    void refusesAWrongContentType() {
        assertFilesRefused(List.of(file("lens.jpg", "image/png", 10)));
    }

    // ---------- viewRequest ----------

    @Test
    @DisplayName("UTC033 viewRequest: CS sees the quote of both eyes, the ticket and the \"-BH\" order")
    void showsAChargeableRequestToCs() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        claim.setEye(WarrantyEye.BOTH);
        prices(1_000_001L, 600_000L);
        item.setQuantity(1);
        warrantyOrder(status(OrderStatusCode.PENDING));
        when(warrantyTicketRepository.findByRxOrderId(ORDER_ID)).thenReturn(Optional.of(ticket()));
        when(deliveryItemRepository.findLatestSuccessfulDeliveryAt(ORDER_ID, DeliveryStatus.SUCCESS))
                .thenReturn(Optional.of(DELIVERED_AT));
        when(attachmentRepository.findByWarrantyRequestId(REQUEST_ID)).thenReturn(List.of(
                stored(1L, "image/jpeg"), stored(2L, "Video/mp4"), stored(3L, null)));

        WarrantyRequestResponse response = service.viewRequest(REQUEST_ID);

        assertThat(response.getQuoteBasis()).isEqualTo(new WarrantyRequestResponse.QuoteBasis(List.of(
                new WarrantyRequestResponse.EyePrice(EyeSide.R, money(500_000)),
                new WarrantyRequestResponse.EyePrice(EyeSide.L, money(500_001))), money(1_000_001)));
        assertThat(response.getWarrantyOrder())
                .isEqualTo(new WarrantyRequestResponse.WarrantyOrderInfo(200L, "RX-100-BH", "PENDING"));
        assertThat(response.getTicketCode()).isEqualTo("WT-2611-001");
        assertThat(response.getWarrantyValidUntil()).isEqualTo(LocalDateTime.of(2027, 11, 20, 10, 0));
        assertThat(response.getMedia()).containsExactly(
                new WarrantyRequestResponse.MediaDto(1L, "IMAGE", "/api/v1/warranty-requests/50/media/1"),
                new WarrantyRequestResponse.MediaDto(2L, "VIDEO", "/api/v1/warranty-requests/50/media/2"),
                new WarrantyRequestResponse.MediaDto(3L, "IMAGE", "/api/v1/warranty-requests/50/media/3"));
    }

    @Test
    @DisplayName("UTC034 viewRequest: quote of the right eye, two pieces")
    void quotesTheRightEye() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        prices(1_000_000L, 600_000L);
        item.setQuantity(2);

        assertThat(service.viewRequest(REQUEST_ID).getQuoteBasis()).isEqualTo(new WarrantyRequestResponse.QuoteBasis(
                List.of(new WarrantyRequestResponse.EyePrice(EyeSide.R, money(1_200_000))), money(1_200_000)));
    }

    @Test
    @DisplayName("UTC035 viewRequest: quote of the left eye, \"-BH\" order without a status")
    void quotesTheLeftEye() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        claim.setEye(WarrantyEye.L);
        prices(1_000_000L, 600_000L);
        warrantyOrder(null);

        WarrantyRequestResponse response = service.viewRequest(REQUEST_ID);

        assertThat(response.getQuoteBasis().eyes())
                .containsExactly(new WarrantyRequestResponse.EyePrice(EyeSide.L, money(600_000)));
        assertThat(response.getWarrantyOrder().status()).isNull();
    }

    @Test
    @DisplayName("UTC036 viewRequest: lens has no price")
    void showsNoQuoteWithoutAPrice() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        prices(null, null);

        assertThat(service.viewRequest(REQUEST_ID).getQuoteBasis()).isNull();
    }

    @Test
    @DisplayName("UTC037 viewRequest: QC sees the inspection, no quote")
    void showsTheInspectionToQc() {
        signIn(QC_ID, null, null, "QC");
        inspected();

        WarrantyRequestResponse response = service.viewRequest(REQUEST_ID);

        assertThat(response.getQcConclusion()).isEqualTo("Coating defect of the factory");
        assertThat(response.getFaultAttribution()).isEqualTo("FACTORY");
        assertThat(response.getQuoteBasis()).isNull();
    }

    @Test
    @DisplayName("UTC038 viewRequest: dealer does not see the inspection")
    void hidesTheInspectionFromTheDealer() {
        signInDealer();
        inspected();

        WarrantyRequestResponse response = service.viewRequest(REQUEST_ID);

        assertThat(response.getWarrantyResult()).isEqualTo(WarrantyResult.CHARGEABLE);
        assertThat(response.getQcConclusion()).isNull();
        assertThat(response.getFaultAttribution()).isNull();
        assertThat(response.getQuoteBasis()).isNull();
        assertThat(response.getWarrantyOrder()).isNull();
    }

    @Test
    @DisplayName("UTC039 viewRequest: Lab Leader sees an earlier request for the same eye")
    void marksARepeatClaim() {
        signIn(26L, null, null, "LAB_LEADER");
        siblings(sibling(40L, ITEM_ID, WarrantyEye.R));

        assertThat(service.viewRequest(REQUEST_ID).isRepeatClaim()).isTrue();
    }

    @Test
    @DisplayName("UTC040 viewRequest: earlier request for both eyes")
    void bothEyesOverlapTheRightEye() {
        signInCs();
        siblings(sibling(40L, ITEM_ID, WarrantyEye.BOTH));

        assertThat(service.viewRequest(REQUEST_ID).isRepeatClaim()).isTrue();
    }

    @Test
    @DisplayName("UTC041 viewRequest: request for both eyes after one for the left eye")
    void theLeftEyeOverlapsBothEyes() {
        signInCs();
        claim.setEye(WarrantyEye.BOTH);
        siblings(sibling(40L, ITEM_ID, WarrantyEye.L));

        assertThat(service.viewRequest(REQUEST_ID).isRepeatClaim()).isTrue();
    }

    @Test
    @DisplayName("UTC042 viewRequest: other requests that do not count as earlier ones")
    void otherRequestsAreNotRepeatClaims() {
        signInCs();
        siblings(sibling(40L, ITEM_ID, WarrantyEye.L), sibling(41L, 12L, WarrantyEye.R), claim,
                sibling(60L, ITEM_ID, WarrantyEye.R));

        assertThat(service.viewRequest(REQUEST_ID).isRepeatClaim()).isFalse();
    }

    @Test
    @DisplayName("UTC043 viewRequest: request does not exist")
    void viewingNeedsARequest() {
        signInCs();

        assertError(() -> service.viewRequest(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC044 viewRequest: not signed in")
    void viewingNeedsAUser() {
        assertError(() -> service.viewRequest(REQUEST_ID), ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("UTC045 viewRequest: request of another dealer")
    void dealerCannotViewAnotherDealersRequest() {
        signIn(1L, 8L, null, "DEALER");

        assertError(() -> service.viewRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- updateRequest ----------

    @Test
    @DisplayName("UTC046 updateRequest: dealer changes line, eye, defect group, description and files")
    void changesASubmittedRequest() {
        signInDealer();
        OrderItem other = item(12L, order, EyeSide.R, EyeSide.L);
        DefectGroup surface = DefectGroup.builder().code("SURFACE").build();
        when(orderItemRepository.findWithDetailsById(12L)).thenReturn(Optional.of(other));
        when(defectGroupRepository.findByCode("SURFACE")).thenReturn(Optional.of(surface));
        when(attachmentRepository.findByWarrantyRequestId(REQUEST_ID)).thenReturn(List.of(stored(1L, "image/jpeg")));

        service.updateRequest(REQUEST_ID, new UpdateWarrantyRequest(3, 12L, WarrantyEye.L, " SURFACE ",
                " Scratched ", null, List.of(1L)), List.of(photo()));

        assertThat(claim.getOrderItem()).isSameAs(other);
        assertThat(claim.getEye()).isEqualTo(WarrantyEye.L);
        assertThat(claim.getDefectGroup()).isSameAs(surface);
        assertThat(claim.getDescription()).isEqualTo("Scratched");
        assertThat(savedFile().getFileUrl()).isEqualTo("warranty-requests/50/stored.jpg");
        verify(entityManager).lock(claim, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        verify(fileStorageService, never()).delete(anyString());

        commit();

        verify(fileStorageService).delete("file-1");
    }

    @Test
    @DisplayName("UTC047 updateRequest: removed file cannot be deleted from the storage")
    void ignoresAStorageErrorAfterTheUpdate() {
        signInDealer();
        when(attachmentRepository.findByWarrantyRequestId(REQUEST_ID)).thenReturn(
                List.of(stored(1L, "image/jpeg"), stored(2L, "image/jpeg"), stored(3L, "image/jpeg")));
        doThrow(new AppException(ErrorCode.FILE_STORAGE_ERROR)).when(fileStorageService).delete("file-1");

        service.updateRequest(REQUEST_ID, change(null, null, null, null, null, List.of(1L, 2L)), List.of());
        commit();

        verify(fileStorageService).delete("file-2");
    }

    @Test
    @DisplayName("UTC048 updateRequest: same line and eye, no file change")
    void keepsTheVersionWithoutAChange() {
        signInDealer();
        hasOneFile();

        service.updateRequest(REQUEST_ID, new UpdateWarrantyRequest(3, ITEM_ID, null, null, null, null, null),
                List.of());

        assertThat(claim.getOrderItem()).isSameAs(item);
        assertThat(claim.getEye()).isEqualTo(WarrantyEye.R);
        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("UTC049 updateRequest: version already increased by the saved fields")
    void doesNotIncreaseTheVersionTwice() {
        signInDealer();
        when(warrantyRequestRepository.saveAndFlush(claim)).thenAnswer(call -> {
            claim.setVersion(4);
            return claim;
        });

        service.updateRequest(REQUEST_ID, change(null, null, null, "Scratched", null, null), List.of(photo()));

        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("UTC050 updateRequest: branch changes only the eye, to both eyes")
    void changesTheEyeToBoth() {
        signInBranch();
        hasOneFile();

        service.updateRequest(REQUEST_ID, change(null, WarrantyEye.BOTH, null, null, null, null), List.of());

        assertThat(claim.getEye()).isEqualTo(WarrantyEye.BOTH);
        verify(warrantyRequestRepository).findOverlappingOpenRequestCodes(ITEM_ID, REQUEST_ID,
                List.of(WarrantyEye.R, WarrantyEye.L, WarrantyEye.BOTH), PageRequest.of(0, 1));
    }

    @Test
    @DisplayName("UTC051 updateRequest: another request for the new eye is open")
    void refusesAnEyeWithAnOpenRequest() {
        signInDealer();
        claim.setEye(WarrantyEye.L);
        when(warrantyRequestRepository.findOverlappingOpenRequestCodes(ITEM_ID, REQUEST_ID,
                List.of(WarrantyEye.R, WarrantyEye.BOTH), PageRequest.of(0, 1))).thenReturn(List.of("WR-2612-002"));

        AppException error = assertNotUpdated(change(null, WarrantyEye.R, null, null, null, null),
                ErrorCode.WARRANTY_REQUEST_OPEN);

        assertThat(error.getArgs()).containsExactly("WR-2612-002");
        assertThat(claim.getEye()).isEqualTo(WarrantyEye.L);
    }

    @Test
    @DisplayName("UTC052 updateRequest: new line has no right eye")
    void refusesALineWithoutTheRightEye() {
        signInDealer();
        when(orderItemRepository.findWithDetailsById(12L)).thenReturn(Optional.of(item(12L, order, EyeSide.L)));

        assertNotUpdated(change(12L, null, null, null, null, null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC053 updateRequest: line has no left eye")
    void refusesALineWithoutTheLeftEye() {
        signInDealer();
        claim.setOrderItem(item(ITEM_ID, order, EyeSide.R));

        assertNotUpdated(change(null, WarrantyEye.L, null, null, null, null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC054 updateRequest: new line belongs to another order")
    void refusesToMoveToAnotherOrder() {
        signInDealer();
        when(orderItemRepository.findWithDetailsById(12L))
                .thenReturn(Optional.of(item(12L, RxOrder.builder().id(101L).build(), EyeSide.R)));

        assertNotUpdated(change(12L, null, null, null, null, null), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC055 updateRequest: new defect group is inactive")
    void refusesToUseAnInactiveDefectGroup() {
        signInDealer();
        coating.setActive(false);

        assertNotUpdated(change(null, null, "COATING", null, null, null), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC056 updateRequest: blank description")
    void refusesABlankDescription() {
        signInDealer();

        assertNotUpdated(change(null, null, null, "  ", null, null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC057 updateRequest: note on a request that is still submitted")
    void refusesANoteOfTheDealer() {
        signInDealer();

        assertNotUpdated(note("More details"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC058 updateRequest: file to remove does not exist")
    void refusesAnUnknownFile() {
        signInDealer();
        hasOneFile();

        assertNotUpdated(change(null, null, null, null, null, List.of(99L)), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC059 updateRequest: last file is removed")
    void keepsAtLeastOneFile() {
        signInDealer();
        hasOneFile();

        assertNotUpdated(change(null, null, null, null, null, List.of(1L)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC060 updateRequest: dealer adds a note and a photo while QC checks the lens")
    void addsAClarification() {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        service.updateRequest(REQUEST_ID, change(null, null, null, null, " See new photo ", List.of()),
                List.of(photo()));

        assertThat(claim.getDescription()).isEqualTo("Coating peels off\n\nSee new photo");
        assertThat(savedFile().getFileName()).isEqualTo("lens.jpg");
    }

    @Test
    @DisplayName("UTC061 updateRequest: dealer adds only a photo while QC checks the lens")
    void addsAPhotoWithoutANote() {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        service.updateRequest(REQUEST_ID, note(null), List.of(photo()));

        assertThat(claim.getDescription()).isEqualTo("Coating peels off");
        assertThat(savedFile().getFileName()).isEqualTo("lens.jpg");
    }

    @Test
    @DisplayName("UTC062 updateRequest: description with the dealer note has 501 characters")
    void refusesATooLongClarification() {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        claim.setDescription("a".repeat(489));

        assertNotUpdated(note("b".repeat(10)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC063 updateRequest: dealer changes the line while QC checks the lens")
    void refusesANewLineAfterAcceptance() {
        assertClarificationRefused(change(12L, null, null, null, null, null));
    }

    @Test
    @DisplayName("UTC064 updateRequest: dealer changes the eye while QC checks the lens")
    void refusesANewEyeAfterAcceptance() {
        assertClarificationRefused(change(null, WarrantyEye.L, null, null, null, null));
    }

    @Test
    @DisplayName("UTC065 updateRequest: dealer changes the defect group while QC checks the lens")
    void refusesANewDefectGroupAfterAcceptance() {
        assertClarificationRefused(change(null, null, "COATING", null, null, null));
    }

    @Test
    @DisplayName("UTC066 updateRequest: dealer changes the description while QC checks the lens")
    void refusesANewDescriptionAfterAcceptance() {
        assertClarificationRefused(change(null, null, null, "Scratched", null, null));
    }

    @Test
    @DisplayName("UTC067 updateRequest: dealer removes a file while QC checks the lens")
    void refusesToRemoveAFileAfterAcceptance() {
        assertClarificationRefused(change(null, null, null, null, null, List.of(1L)));
    }

    @Test
    @DisplayName("UTC068 updateRequest: QC has already recorded a time")
    void refusesAnUpdateAfterTheInspection() {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        claim.setQcAt(NOW);

        assertNotUpdated(note("More details"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC069 updateRequest: QC has decided")
    void refusesAnUpdateAfterTheDecision() {
        signInDealer();
        accepted(WarrantyProcessingStatus.CHARGEABLE);

        assertNotUpdated(note("More details"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC070 updateRequest: request was rejected by CS")
    void refusesAnUpdateOfARejectedRequest() {
        signInDealer();
        claim.setRequestStatus(WarrantyRequestStatus.REJECTED_BY_CS);

        assertNotUpdated(note("More details"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC071 updateRequest: CS adds a note to a submitted request")
    void addsACsNote() {
        signInCs();
        hasOneFile();

        service.updateRequest(REQUEST_ID, change(null, null, null, null, " Called the dealer ", List.of()), List.of());

        assertThat(claim.getDescription()).isEqualTo("Coating peels off\n\nCalled the dealer");
        verify(warrantyRequestRepository).saveAndFlush(claim);
        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("UTC072 updateRequest: CS note, description has exactly 500 characters")
    void acceptsTheLongestCsNote() {
        signInCs();
        hasOneFile();
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        claim.setDescription("a".repeat(488));

        service.updateRequest(REQUEST_ID, note("b".repeat(10)), List.of());

        assertThat(claim.getDescription()).hasSize(500);
    }

    @Test
    @DisplayName("UTC073 updateRequest: CS note, description would have 501 characters")
    void refusesATooLongCsNote() {
        signInCs();
        claim.setDescription("a".repeat(489));

        assertNotUpdated(note("b".repeat(10)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC074 updateRequest: CS note on a request without a description")
    void addsACsNoteToAnEmptyDescription() {
        signInCs();
        hasOneFile();
        claim.setDescription(null);

        service.updateRequest(REQUEST_ID, note("Called the dealer"), List.of());

        assertThat(claim.getDescription()).isEqualTo("Called the dealer");
    }

    @Test
    @DisplayName("UTC075 updateRequest: CS sends no note")
    void refusesAMissingCsNote() {
        signInCs();

        assertNotUpdated(note(null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC076 updateRequest: CS sends a blank note")
    void refusesABlankCsNote() {
        signInCs();

        assertNotUpdated(note(" "), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC077 updateRequest: CS changes the line")
    void csCannotChangeTheLine() {
        assertCsUpdateRefused(change(12L, null, null, null, null, null));
    }

    @Test
    @DisplayName("UTC078 updateRequest: CS changes the eye")
    void csCannotChangeTheEye() {
        assertCsUpdateRefused(change(null, WarrantyEye.L, null, null, null, null));
    }

    @Test
    @DisplayName("UTC079 updateRequest: CS changes the defect group")
    void csCannotChangeTheDefectGroup() {
        assertCsUpdateRefused(change(null, null, "COATING", null, null, null));
    }

    @Test
    @DisplayName("UTC080 updateRequest: CS changes the description")
    void csCannotChangeTheDescription() {
        assertCsUpdateRefused(change(null, null, null, "Scratched", null, null));
    }

    @Test
    @DisplayName("UTC081 updateRequest: CS removes a file")
    void csCannotRemoveAFile() {
        assertCsUpdateRefused(change(null, null, null, null, null, List.of(1L)));
    }

    @Test
    @DisplayName("UTC082 updateRequest: CS adds a file")
    void csCannotAddAFile() {
        signInCs();

        assertError(() -> service.updateRequest(REQUEST_ID, note("Called the dealer"), List.of(photo())),
                ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        verify(warrantyRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC083 updateRequest: user with the roles Sales and CS removes a file")
    void salesWithTheCsRoleCannotRemoveAFile() {
        signIn(SALES_ID, null, null, "SALES", "CS");

        assertError(() -> service.updateRequest(REQUEST_ID, change(null, null, null, null, null, List.of(1L)), null),
                ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC084 updateRequest: CS note after the QC decision")
    void refusesACsNoteAfterTheDecision() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);

        assertNotUpdated(note("Called the dealer"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC085 updateRequest: CS note on a cancelled request")
    void refusesACsNoteOnACancelledRequest() {
        signInCs();
        claim.setRequestStatus(WarrantyRequestStatus.CANCELLED);

        assertNotUpdated(note("Called the dealer"), ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC086 updateRequest: order has no warranty ticket")
    void csNoteNeedsATicket() {
        signInCs();
        when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(false);

        assertNotUpdated(note("Called the dealer"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC087 updateRequest: role that cannot update requests")
    void qcCannotUpdateARequest() {
        signIn(QC_ID, null, null, "QC");

        assertNotUpdated(note("Checked"), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC088 updateRequest: request was changed by another user")
    void refusesAStaleUpdate() {
        signInDealer();
        claim.setVersion(4);

        assertNotUpdated(change(null, null, null, "Scratched", null, null), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC089 updateRequest: request does not exist")
    void updatingNeedsARequest() {
        signInDealer();

        assertError(() -> service.updateRequest(999L, note(null), List.of()), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC090 updateRequest: order was deleted")
    void updatingNeedsAnOrder() {
        signInDealer();
        when(rxOrderRepository.findByIdAndDeletedFalseForUpdate(ORDER_ID)).thenReturn(Optional.empty());

        assertNotUpdated(change(null, null, null, "Scratched", null, null), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC091 updateRequest: not signed in")
    void updatingNeedsAUser() {
        assertNotUpdated(change(null, null, null, "Scratched", null, null), ErrorCode.UNAUTHORIZED);
    }

    // ---------- cancelOwnRequest ----------

    @Test
    @DisplayName("UTC092 cancelOwnRequest: sender cancels a submitted request")
    void cancelsARequest() {
        signInDealer();

        WarrantyRequestResponse response = service.cancelOwnRequest(REQUEST_ID);

        assertThat(response.getRequestStatus()).isEqualTo(WarrantyRequestStatus.CANCELLED);
        assertThat(response.getClosedAt()).isEqualTo(NOW);
        verify(warrantyRequestRepository).saveAndFlush(claim);
    }

    @Test
    @DisplayName("UTC093 cancelOwnRequest: request was already accepted")
    void refusesToCancelAnAcceptedRequest() {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertError(() -> service.cancelOwnRequest(REQUEST_ID), ErrorCode.WARRANTY_REQUEST_LOCKED);
        verify(warrantyRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC094 cancelOwnRequest: request was sent by another account of the dealer")
    void refusesToCancelTheRequestOfAnotherAccount() {
        signIn(3L, DEALER_ID, null, "DEALER");

        assertError(() -> service.cancelOwnRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC095 cancelOwnRequest: request does not exist")
    void cancellingNeedsARequest() {
        signInDealer();

        assertError(() -> service.cancelOwnRequest(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC096 cancelOwnRequest: not signed in")
    void cancellingNeedsAUser() {
        assertError(() -> service.cancelOwnRequest(REQUEST_ID), ErrorCode.UNAUTHORIZED);
    }

    // ---------- requestPhysicalLens ----------

    @Test
    @DisplayName("UTC097 requestPhysicalLens: QC asks for the lens, CS is informed")
    void asksForTheLens() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        csRecipients("cs01@ipoms.vn", null, " ", "cs01@ipoms.vn");

        WarrantyRequestResponse response = service.requestPhysicalLens(REQUEST_ID, " Photo is not clear ");

        assertThat(response.getOldLensStatus()).isEqualTo(OldLensStatus.WAITING_RETURN);
        assertThat(response.getPhysicalLensReason()).isEqualTo("Photo is not clear");
        assertThat(claim.getPhysicalLensRequestedBy().getId()).isEqualTo(QC_ID);
        assertThat(claim.getPhysicalLensRequestedAt()).isEqualTo(NOW);
        verifyNoInteractions(emailService);

        commit();

        verify(emailService).send(eq("cs01@ipoms.vn"), eq("QC yêu cầu gửi tròng về: WR-2612-001"), anyString(),
                eq(false));
    }

    @Test
    @DisplayName("UTC098 requestPhysicalLens: e-mail to CS cannot be sent")
    void ignoresAMailErrorOfTheLensRequest() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        csRecipients("cs01@ipoms.vn");
        doThrow(new IllegalStateException("smtp")).when(emailService)
                .send(anyString(), anyString(), anyString(), eq(false));

        service.requestPhysicalLens(REQUEST_ID, "Photo is not clear");
        commit();

        assertThat(claim.getOldLensStatus()).isEqualTo(OldLensStatus.WAITING_RETURN);
    }

    @Test
    @DisplayName("UTC099 requestPhysicalLens: dealer already announced the lens")
    void refusesALensThatWillBeSent() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        claim.setOldLensStatus(OldLensStatus.WILL_BE_SENT);

        assertLensNotRequested(REQUEST_ID, ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC100 requestPhysicalLens: request is not accepted yet")
    void refusesTheLensOfASubmittedRequest() {
        signIn(QC_ID, null, null, "QC");

        assertLensNotRequested(REQUEST_ID, ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC101 requestPhysicalLens: QC has decided")
    void refusesTheLensAfterTheDecision() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.CHARGEABLE);

        assertLensNotRequested(REQUEST_ID, ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC102 requestPhysicalLens: request does not exist")
    void theLensNeedsARequest() {
        assertLensNotRequested(999L, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC103 requestPhysicalLens: order has no warranty ticket")
    void theLensNeedsATicket() {
        when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(false);

        assertLensNotRequested(REQUEST_ID, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC104 requestPhysicalLens: not signed in")
    void theLensNeedsAUser() {
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertLensNotRequested(REQUEST_ID, ErrorCode.UNAUTHORIZED);
    }

    // ---------- markOldLensSentBack ----------

    @Test
    @DisplayName("UTC105 markOldLensSentBack: lens of a submitted request")
    void recordsASentLens() {
        signInCs();

        WarrantyRequestResponse response = service.markOldLensSentBack(REQUEST_ID, 3);

        assertThat(response.getOldLensStatus()).isEqualTo(OldLensStatus.SENT_BACK);
        assertThat(claim.getOldLensReceivedAt()).isNull();
        verify(warrantyRequestRepository).saveAndFlush(claim);
    }

    @Test
    @DisplayName("UTC106 markOldLensSentBack: no version is sent")
    void recordsASentLensWithoutAVersion() {
        signInCs();
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        claim.setOldLensStatus(OldLensStatus.WAITING_RETURN);

        assertThat(service.markOldLensSentBack(REQUEST_ID, null).getOldLensStatus())
                .isEqualTo(OldLensStatus.SENT_BACK);
    }

    @Test
    @DisplayName("UTC107 markOldLensSentBack: lens was already sent back")
    void refusesASecondSending() {
        signInCs();
        claim.setOldLensStatus(OldLensStatus.SENT_BACK);

        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 3), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC108 markOldLensSentBack: request is closed")
    void refusesTheLensOfAClosedRequest() {
        signInCs();
        accepted(WarrantyProcessingStatus.CLOSED);

        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 3), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC109 markOldLensSentBack: request is cancelled")
    void refusesTheLensOfACancelledRequest() {
        signInCs();
        claim.setRequestStatus(WarrantyRequestStatus.CANCELLED);

        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 3), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC110 markOldLensSentBack: request was changed by another user")
    void refusesAStaleLensUpdate() {
        signInCs();

        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 2), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC111 markOldLensSentBack: request does not exist")
    void theSentLensNeedsARequest() {
        signInCs();

        assertLensNotUpdated(() -> service.markOldLensSentBack(999L, 3), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC112 markOldLensSentBack: order has no warranty ticket")
    void theSentLensNeedsATicket() {
        signInCs();
        when(warrantyTicketRepository.existsByRxOrderId(ORDER_ID)).thenReturn(false);

        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 3), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC113 markOldLensSentBack: not signed in")
    void theSentLensNeedsAUser() {
        assertLensNotUpdated(() -> service.markOldLensSentBack(REQUEST_ID, 3), ErrorCode.UNAUTHORIZED);
    }

    // ---------- markOldLensReceived ----------

    @Test
    @DisplayName("UTC114 markOldLensReceived: lens arrived at the lab")
    void recordsAReceivedLens() {
        signInCs();
        claim.setOldLensStatus(OldLensStatus.SENT_BACK);

        WarrantyRequestResponse response = service.markOldLensReceived(REQUEST_ID, 3);

        assertThat(response.getOldLensStatus()).isEqualTo(OldLensStatus.RECEIVED_AT_LAB);
        assertThat(response.getOldLensReceivedAt()).isEqualTo(NOW);
        assertThat(claim.getOldLensReceivedBy().getId()).isEqualTo(CS_ID);
    }

    @Test
    @DisplayName("UTC115 markOldLensReceived: lens was already received")
    void refusesASecondReceipt() {
        signInCs();
        claim.setOldLensStatus(OldLensStatus.RECEIVED_AT_LAB);

        assertLensNotUpdated(() -> service.markOldLensReceived(REQUEST_ID, 3), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    // ---------- acceptClaim ----------

    @Test
    @DisplayName("UTC116 acceptClaim: CS accepts a submitted request")
    void acceptsARequest() {
        signInCs();
        User cs = User.builder().id(CS_ID).username("cs01").build();
        when(userRepository.findById(CS_ID)).thenReturn(Optional.of(cs));

        WarrantyRequestResponse response = service.acceptClaim(REQUEST_ID);

        assertThat(response.getRequestStatus()).isEqualTo(WarrantyRequestStatus.ACCEPTED);
        assertThat(response.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.AWAITING_QC);
        assertThat(claim.getReceivedBy()).isSameAs(cs);
        assertThat(claim.getReceivedAt()).isEqualTo(NOW);
        verify(warrantyRequestRepository).saveAndFlush(claim);
    }

    @Test
    @DisplayName("UTC117 acceptClaim: request is not submitted any more")
    void refusesToAcceptTwice() {
        signInCs();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertError(() -> service.acceptClaim(REQUEST_ID), ErrorCode.BAD_REQUEST);
        verify(warrantyRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC118 acceptClaim: request does not exist")
    void acceptingNeedsARequest() {
        signInCs();

        assertError(() -> service.acceptClaim(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC119 acceptClaim: account does not exist")
    void acceptingNeedsAnAccount() {
        signInCs();

        assertError(() -> service.acceptClaim(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(claim.getRequestStatus()).isEqualTo(WarrantyRequestStatus.SUBMITTED);
    }

    @Test
    @DisplayName("UTC120 acceptClaim: not signed in")
    void acceptingNeedsAUser() {
        assertError(() -> service.acceptClaim(REQUEST_ID), ErrorCode.UNAUTHORIZED);
    }

    // ---------- rejectClaim ----------

    @Test
    @DisplayName("UTC121 rejectClaim: CS rejects a submitted request")
    void rejectsARequest() {
        signInCs();

        WarrantyRequestResponse response = service.rejectClaim(REQUEST_ID, "Out of the warranty period");

        assertThat(response.getRequestStatus()).isEqualTo(WarrantyRequestStatus.REJECTED_BY_CS);
        assertThat(response.getCsRejectReason()).isEqualTo("Out of the warranty period");
        assertThat(response.getClosedAt()).isEqualTo(NOW);
        verify(warrantyRequestRepository).saveAndFlush(claim);
    }

    @Test
    @DisplayName("UTC122 rejectClaim: no reason")
    void rejectingNeedsAReason() {
        signInCs();

        assertError(() -> service.rejectClaim(REQUEST_ID, null), ErrorCode.BAD_REQUEST);
        assertThat(claim.getRequestStatus()).isEqualTo(WarrantyRequestStatus.SUBMITTED);
    }

    @Test
    @DisplayName("UTC123 rejectClaim: blank reason")
    void rejectingRefusesABlankReason() {
        signInCs();

        assertError(() -> service.rejectClaim(REQUEST_ID, "  "), ErrorCode.BAD_REQUEST);
        assertThat(claim.getRequestStatus()).isEqualTo(WarrantyRequestStatus.SUBMITTED);
    }

    @Test
    @DisplayName("UTC124 rejectClaim: request does not exist")
    void rejectingNeedsARequest() {
        signInCs();

        assertError(() -> service.rejectClaim(999L, "Out of the warranty period"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // UTC170 checks UC-CS-11 step 4.1 and fails until rejectClaim checks the status.
    @Test
    @DisplayName("UTC170 rejectClaim: request was already accepted")
    void refusesToRejectAnAcceptedRequest() {
        signInCs();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertError(() -> service.rejectClaim(REQUEST_ID, "Out of the warranty period"), ErrorCode.BAD_REQUEST);
        assertThat(claim.getRequestStatus()).isEqualTo(WarrantyRequestStatus.ACCEPTED);
    }

    // ---------- qcInspectClaim ----------

    @Test
    @DisplayName("UTC125 qcInspectClaim: free warranty creates the \"-BH\" order")
    void approvesAFreeWarranty() {
        awaitingInspection();

        WarrantyRequestResponse response = service.qcInspectClaim(REQUEST_ID, inspection(WarrantyResult.FREE, null));

        assertThat(response.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.APPROVED_FREE);
        assertThat(response.getWarrantyResult()).isEqualTo(WarrantyResult.FREE);
        assertThat(response.getQcConclusion()).isEqualTo("Coating defect of the factory");
        assertThat(response.getFaultAttribution()).isEqualTo("FACTORY");
        assertThat(response.isAgreedWithLabLeader()).isTrue();
        assertThat(claim.getQcBy().getEmployeeCode()).isEqualTo("QC01");
        assertThat(claim.getQcAt()).isEqualTo(NOW);
        verify(rxOrderService).createFreeWarrantyOrder(REQUEST_ID, QC_ID);
    }

    @Test
    @DisplayName("UTC126 qcInspectClaim: chargeable warranty creates no order")
    void decidesAChargeableWarranty() {
        awaitingInspection();

        WarrantyRequestResponse response =
                service.qcInspectClaim(REQUEST_ID, inspection(WarrantyResult.CHARGEABLE, null));

        assertThat(response.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CHARGEABLE);
        assertThat(response.getClosedAt()).isNull();
        verifyNoInteractions(rxOrderService);
    }

    @Test
    @DisplayName("UTC127 qcInspectClaim: rejected with a reason of 255 characters")
    void rejectsAfterTheInspection() {
        awaitingInspection();
        String reason = "a".repeat(255);

        WarrantyRequestResponse response =
                service.qcInspectClaim(REQUEST_ID, inspection(WarrantyResult.REJECTED, " " + reason + " "));

        assertThat(response.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.REJECTED);
        assertThat(claim.getCloseReason()).isEqualTo(reason);
        assertThat(response.getClosedAt()).isEqualTo(NOW);
        verifyNoInteractions(rxOrderService);
    }

    @Test
    @DisplayName("UTC128 qcInspectClaim: rejected with a reason of 256 characters")
    void refusesATooLongRejectReason() {
        awaitingInspection();

        AppException error = assertNotInspected(inspection(WarrantyResult.REJECTED, "a".repeat(256)),
                ErrorCode.VALIDATION_FAILED);

        assertThat(error.getFieldErrors()).containsExactly(new ErrorResponse.FieldViolation(
                "rejectReason", "Enter a reject reason of at most 255 characters."));
    }

    @Test
    @DisplayName("UTC129 qcInspectClaim: rejected without a reason")
    void refusesAMissingRejectReason() {
        awaitingInspection();

        assertNotInspected(inspection(WarrantyResult.REJECTED, null), ErrorCode.VALIDATION_FAILED);
    }

    @Test
    @DisplayName("UTC130 qcInspectClaim: repeat claim, old lens is not at the lab")
    void refusesAFreeRepeatClaimWithoutTheLens() {
        awaitingInspection();
        siblings(sibling(40L, ITEM_ID, WarrantyEye.R));

        assertNotInspected(inspection(WarrantyResult.FREE, null), ErrorCode.WARRANTY_OLD_LENS_REQUIRED_FOR_FREE);
    }

    @Test
    @DisplayName("UTC131 qcInspectClaim: repeat claim, old lens is at the lab")
    void approvesAFreeRepeatClaimWithTheLens() {
        awaitingInspection();
        claim.setOldLensStatus(OldLensStatus.RECEIVED_AT_LAB);
        siblings(sibling(40L, ITEM_ID, WarrantyEye.R));

        assertThat(service.qcInspectClaim(REQUEST_ID, inspection(WarrantyResult.FREE, null)).getProcessingStatus())
                .isEqualTo(WarrantyProcessingStatus.APPROVED_FREE);
    }

    @Test
    @DisplayName("UTC132 qcInspectClaim: requested lens is not returned yet")
    void waitsForTheRequestedLens() {
        awaitingInspection();
        claim.setOldLensStatus(OldLensStatus.WAITING_RETURN);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC133 qcInspectClaim: requested lens is on its way")
    void waitsForTheSentLens() {
        awaitingInspection();
        claim.setOldLensStatus(OldLensStatus.SENT_BACK);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.OLD_LENS_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC134 qcInspectClaim: request is not accepted yet")
    void refusesToInspectASubmittedRequest() {
        signIn(QC_ID, null, null, "QC");

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC135 qcInspectClaim: request was already inspected")
    void refusesASecondInspection() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.CHARGEABLE);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC136 qcInspectClaim: request was changed by another user")
    void refusesAStaleInspection() {
        awaitingInspection();
        claim.setVersion(4);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC137 qcInspectClaim: request does not exist")
    void inspectingNeedsARequest() {
        assertError(() -> service.qcInspectClaim(999L, inspection(WarrantyResult.CHARGEABLE, null)),
                ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC138 qcInspectClaim: not signed in")
    void inspectingNeedsAUser() {
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("UTC139 qcInspectClaim: account has no employee record")
    void inspectingNeedsAnEmployee() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertNotInspected(inspection(WarrantyResult.CHARGEABLE, null), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- createFreeWarrantyOrder ----------

    @Test
    @DisplayName("UTC140 createFreeWarrantyOrder: Lab Leader creates the free \"-BH\" order")
    void createsAFreeWarrantyOrder() {
        signIn(26L, null, null, "LAB_LEADER");
        accepted(WarrantyProcessingStatus.APPROVED_FREE);
        warrantyOrder(status(OrderStatusCode.RECEIVED));

        WarrantyRequestResponse response = service.createFreeWarrantyOrder(REQUEST_ID);

        verify(rxOrderService).createFreeWarrantyOrder(REQUEST_ID, 26L);
        assertThat(response.getWarrantyOrder().orderCode()).isEqualTo("RX-100-BH");
    }

    @Test
    @DisplayName("UTC141 createFreeWarrantyOrder: not signed in")
    void theFreeOrderNeedsAUser() {
        assertError(() -> service.createFreeWarrantyOrder(REQUEST_ID), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(rxOrderService);
    }

    // ---------- createWarrantyOrder ----------

    @Test
    @DisplayName("UTC142 createWarrantyOrder: chargeable \"-BH\" order")
    void createsAChargeableWarrantyOrder() {
        var request = new CreateWarrantyOrderRequest(DiscountInput.PERCENT, BigDecimal.TEN, null, false, null, false);
        var submitted = SubmitRxOrderResponse.builder().id(200L).orderCode("RX-100-BH").build();
        when(rxOrderService.submitWarrantyOrder(REQUEST_ID, request)).thenReturn(submitted);

        assertThat(service.createWarrantyOrder(REQUEST_ID, request)).isSameAs(submitted);
    }

    // ---------- declineChargeableWarranty ----------

    @Test
    @DisplayName("UTC143 declineChargeableWarranty: request without a \"-BH\" order")
    void closesADeclinedRequest() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);

        WarrantyRequestResponse response = service.declineChargeableWarranty(REQUEST_ID, decline());

        assertThat(response.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CLOSED);
        assertThat(claim.getCloseReason()).isEqualTo("Price is too high");
        verify(warrantyRequestRepository).flush();
        verifyNoInteractions(orderStateMachineService, labOrderService);
    }

    @Test
    @DisplayName("UTC144 declineChargeableWarranty: \"-BH\" orders that have not started are cancelled")
    void cancelsTheUnstartedWarrantyOrders() {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        RxOrder pending = warrantyOrder(201L, OrderStatusCode.PENDING);
        RxOrder returned = warrantyOrder(202L, OrderStatusCode.RETURNED);
        RxOrder received = warrantyOrder(203L, OrderStatusCode.RECEIVED);
        RxOrder cancelled = warrantyOrder(204L, OrderStatusCode.CANCELLED);
        when(rxOrderRepository.findByWarrantyRequestIdForUpdate(REQUEST_ID))
                .thenReturn(List.of(pending, returned, received, cancelled));
        lenient().when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(203L))
                .thenReturn(List.of(historyOf(OrderStatusCode.RECEIVED)));
        lenient().when(productionJobRepository.findByRxOrderId(203L))
                .thenReturn(List.of(ProductionJob.builder().id(31L).build()));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(31L)))
                .thenReturn(List.of(new StageExecution()));

        service.declineChargeableWarranty(REQUEST_ID, decline());

        verify(orderStateMachineService).transition(201L, OrderStatusCode.CANCELLED, "Price is too high", CS_ID);
        verify(orderStateMachineService).transition(202L, OrderStatusCode.CANCELLED, "Price is too high", CS_ID);
        verify(labOrderService).cancelOrder(203L, Map.of("reason", "Price is too high"), CS_ID);
        assertThat(pending.getCloseReason()).isEqualTo("Price is too high");
        assertThat(cancelled.getCloseReason()).isNull();
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CLOSED);
    }

    @Test
    @DisplayName("UTC145 declineChargeableWarranty: \"-BH\" order is in production")
    void refusesToDeclineDuringProduction() {
        assertStartedOrderRefused(OrderStatusCode.IN_PROCESS);
    }

    @Test
    @DisplayName("UTC146 declineChargeableWarranty: \"-BH\" order was in production before")
    void refusesToDeclineAfterProductionStarted() {
        lenient().when(orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(201L))
                .thenReturn(List.of(historyOf(OrderStatusCode.IN_PROCESS)));

        assertStartedOrderRefused(OrderStatusCode.WAITING_BLANK);
    }

    @Test
    @DisplayName("UTC147 declineChargeableWarranty: a stage of the \"-BH\" order has started")
    void refusesToDeclineAfterAStageStarted() {
        when(productionJobRepository.findByRxOrderId(201L))
                .thenReturn(List.of(ProductionJob.builder().id(31L).build()));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(31L)))
                .thenReturn(List.of(StageExecution.builder().startedAt(NOW).build()));

        assertStartedOrderRefused(OrderStatusCode.READY_FOR_PRODUCTION);
    }

    @Test
    @DisplayName("UTC148 declineChargeableWarranty: request is not accepted")
    void refusesToDeclineASubmittedRequest() {
        signInCs();

        assertNotDeclined(REQUEST_ID, ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC149 declineChargeableWarranty: request is free of charge")
    void refusesToDeclineAFreeRequest() {
        signInCs();
        accepted(WarrantyProcessingStatus.APPROVED_FREE);

        assertNotDeclined(REQUEST_ID, ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC150 declineChargeableWarranty: request was changed by another user")
    void refusesAStaleDecline() {
        signInCs();
        claim.setVersion(4);

        assertNotDeclined(REQUEST_ID, ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC151 declineChargeableWarranty: request does not exist")
    void decliningNeedsARequest() {
        signInCs();

        assertNotDeclined(999L, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC152 declineChargeableWarranty: user is not CS")
    void decliningNeedsCs() {
        signInDealer();

        assertNotDeclined(REQUEST_ID, ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC153 declineChargeableWarranty: CS session without a user id")
    void decliningNeedsAUserId() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "cs01", null, List.of(new SimpleGrantedAuthority("ROLE_CS"))));

        assertNotDeclined(REQUEST_ID, ErrorCode.UNAUTHORIZED);
    }

    // ---------- loadEvidence ----------

    @Test
    @DisplayName("UTC154 loadEvidence: photo of a request")
    void loadsAFile() {
        signInDealer();
        var content = new ByteArrayResource(new byte[] {1});
        evidence("image/jpeg");
        when(fileStorageService.load("file-1")).thenReturn(content);

        assertThat(service.loadEvidence(REQUEST_ID, 1L))
                .isEqualTo(new WarrantyRequestService.EvidenceFile(content, "lens-1.jpg", "image/jpeg"));
    }

    @Test
    @DisplayName("UTC155 loadEvidence: file does not belong to the request")
    void loadingNeedsAFile() {
        signInDealer();

        assertError(() -> service.loadEvidence(REQUEST_ID, 99L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC156 loadEvidence: file without a media type")
    void refusesAFileWithoutMediaType() {
        signInDealer();
        evidence(null);

        assertError(() -> service.loadEvidence(REQUEST_ID, 1L), ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(fileStorageService);
    }

    @Test
    @DisplayName("UTC157 loadEvidence: media type is not allowed")
    void refusesAnotherMediaType() {
        signInDealer();
        evidence("text/html");

        assertError(() -> service.loadEvidence(REQUEST_ID, 1L), ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(fileStorageService);
    }

    // ---------- searchRequests ----------

    @Test
    @DisplayName("UTC158 searchRequests: CS sees every request with its ticket, delivery and \"-BH\" order")
    void listsTheRequestsForCs() {
        signInCs();
        inspected();
        found(claim);
        when(warrantyTicketRepository.findByRxOrderIdIn(List.of(ORDER_ID))).thenReturn(List.of(ticket()));
        var delivery = mock(DeliveryItemRepository.LatestDeliveryDate.class);
        when(delivery.getOrderId()).thenReturn(ORDER_ID);
        when(delivery.getDeliveredAt()).thenReturn(DELIVERED_AT);
        when(deliveryItemRepository.findLatestSuccessfulDeliveryDates(List.of(ORDER_ID), DeliveryStatus.SUCCESS))
                .thenReturn(List.of(delivery));
        RxOrder first = warrantyOrder(201L, OrderStatusCode.CANCELLED);
        RxOrder newest = warrantyOrder(202L, OrderStatusCode.PENDING);
        when(rxOrderRepository.findByWarrantyRequestIdInAndDeletedFalseOrderByIdAsc(List.of(REQUEST_ID)))
                .thenReturn(List.of(first, newest));
        siblings(claim, sibling(40L, ITEM_ID, WarrantyEye.R));

        var page = service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(1);
        WarrantyRequestResponse row = page.getContent().get(0);
        assertThat(row.getRequestCode()).isEqualTo("WR-2612-001");
        assertThat(row.getTicketCode()).isEqualTo("WT-2611-001");
        assertThat(row.getWarrantyValidUntil()).isEqualTo(LocalDateTime.of(2027, 11, 20, 10, 0));
        assertThat(row.isRepeatClaim()).isTrue();
        assertThat(row.getWarrantyOrder().id()).isEqualTo(202L);
        assertThat(row.getQcConclusion()).isEqualTo("Coating defect of the factory");
    }

    @Test
    @DisplayName("UTC159 searchRequests: dealer sees only its own requests, without the inspection")
    void listsTheRequestsOfTheDealer() {
        signInDealer();
        inspected();
        found(claim);

        var page = service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(WarrantyRequestResponse::getQcConclusion).containsOnlyNulls();
        CriteriaBuilder builder = applyScope();
        verify(builder).equal(any(), eq((Object) DEALER_ID));
    }

    @Test
    @DisplayName("UTC160 searchRequests: branch sees only the requests of its branch")
    void listsTheRequestsOfTheBranch() {
        signInBranch();
        found(claim);

        service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        CriteriaBuilder builder = applyScope();
        verify(builder).equal(any(), eq((Object) BRANCH_ID));
        verify(builder).equal(any(), eq((Object) DEALER_ID));
    }

    @Test
    @DisplayName("UTC161 searchRequests: Sales sees only the requests of the assigned dealers")
    void listsTheRequestsOfTheSales() {
        signInSales();
        found(claim);

        service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        CriteriaBuilder builder = applyScope();
        verify(builder).equal(any(), eq((Object) SALES_ID));
        verify(builder).exists(any());
    }

    @Test
    @DisplayName("UTC162 searchRequests: other role sees nothing")
    void listsNothingForOtherRoles() {
        signIn(40L, null, null, "ACCOUNTANT");
        found();

        assertThat(service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20)).getContent()).isEmpty();

        verify(applyScope()).disjunction();
    }

    @Test
    @DisplayName("UTC163 searchRequests: branch role without a branch")
    void branchRoleNeedsABranch() {
        signIn(2L, DEALER_ID, null, "BRANCH");

        assertScopeRefused();
    }

    @Test
    @DisplayName("UTC164 searchRequests: branch role without a dealer")
    void branchRoleNeedsADealer() {
        signIn(2L, null, BRANCH_ID, "BRANCH");

        assertScopeRefused();
    }

    @Test
    @DisplayName("UTC165 searchRequests: dealer role without a dealer")
    void dealerRoleNeedsADealer() {
        signIn(1L, null, null, "DEALER");

        assertScopeRefused();
    }

    @Test
    @DisplayName("UTC166 searchRequests: no request matches")
    void listsNoRequest() {
        signInCs();
        found();

        var page = service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isZero();
        verifyNoInteractions(warrantyTicketRepository, deliveryItemRepository, rxOrderRepository);
    }

    @Test
    @DisplayName("UTC167 searchRequests: not signed in")
    void listingNeedsAUser() {
        assertError(() -> service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20)),
                ErrorCode.UNAUTHORIZED);
    }

    // ---------- getRequestDetail ----------

    @Test
    @DisplayName("UTC168 getRequestDetail: existing request")
    void readsARequest() {
        assertThat(service.getRequestDetail(REQUEST_ID)).isSameAs(claim);
    }

    @Test
    @DisplayName("UTC169 getRequestDetail: request does not exist")
    void readingNeedsARequest() {
        assertError(() -> service.getRequestDetail(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- data ----------

    private void signIn(Long userId, Long dealerId, Long branchId, String... roles) {
        var authorities = Stream.of(roles).map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        var principal = UserPrincipal.builder().id(userId).username("user").dealerId(dealerId).branchId(branchId)
                .authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void signInDealer() {
        signIn(1L, DEALER_ID, null, "DEALER");
    }

    private void signInBranch() {
        signIn(2L, DEALER_ID, BRANCH_ID, "BRANCH");
    }

    private void signInSales() {
        signIn(SALES_ID, null, null, "SALES");
    }

    private void signInCs() {
        signIn(CS_ID, null, null, "CS");
    }

    private void accepted(WarrantyProcessingStatus processingStatus) {
        claim.setRequestStatus(WarrantyRequestStatus.ACCEPTED);
        claim.setProcessingStatus(processingStatus);
    }

    private void inspected() {
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        claim.setWarrantyResult(WarrantyResult.CHARGEABLE);
        claim.setQcConclusion("Coating defect of the factory");
        claim.setFaultAttribution("FACTORY");
        claim.setQcAt(NOW);
    }

    private void awaitingInspection() {
        signIn(QC_ID, null, null, "QC");
        accepted(WarrantyProcessingStatus.AWAITING_QC);
        lenient().when(employeeRepository.findByUserId(QC_ID))
                .thenReturn(Optional.of(Employee.builder().employeeCode("QC01").fullName("Pham Dung").build()));
    }

    private void csRecipients(String... emails) {
        when(userRepository.findActiveRecipientsByRoleCode("CS")).thenReturn(
                Stream.of(emails).map(email -> (User) User.builder().email(email).build()).toList());
    }

    private void prices(Long pair, Long piece) {
        item.setLensProduct(LensProduct.builder().retailPricePair(pair == null ? null : money(pair))
                .retailPricePiece(piece == null ? null : money(piece)).build());
    }

    private void warrantyOrder(OrderStatus status) {
        when(rxOrderRepository.findFirstByWarrantyRequestIdAndDeletedFalseOrderByIdDesc(REQUEST_ID)).thenReturn(
                Optional.of(RxOrder.builder().id(200L).orderCode("RX-100-BH").orderStatus(status).build()));
    }

    private RxOrder warrantyOrder(Long id, OrderStatusCode code) {
        return RxOrder.builder().id(id).orderCode("RX-100-BH").orderStatus(status(code)).warrantyRequest(claim)
                .build();
    }

    private WarrantyTicket ticket() {
        return WarrantyTicket.builder().id(1L).ticketCode("WT-2611-001").rxOrder(order).build();
    }

    private void siblings(WarrantyRequest... requests) {
        when(warrantyRequestRepository.findNonCancelledByOrderItemIds(List.of(ITEM_ID))).thenReturn(List.of(requests));
    }

    private WarrantyRequest sibling(Long id, Long itemId, WarrantyEye eye) {
        return WarrantyRequest.builder().id(id).orderItem(item(itemId, order)).eye(eye).build();
    }

    private void hasOneFile() {
        when(attachmentRepository.findByWarrantyRequestId(REQUEST_ID)).thenReturn(List.of(stored(1L, "image/jpeg")));
    }

    private void evidence(String mimeType) {
        when(attachmentRepository.findByIdAndWarrantyRequestId(1L, REQUEST_ID))
                .thenReturn(Optional.of(stored(1L, mimeType)));
    }

    private void found(WarrantyRequest... requests) {
        when(warrantyRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(requests), PageRequest.of(0, 20), requests.length));
    }

    /** Runs the filter given to the repository, so the data scope it adds can be checked. */
    @SuppressWarnings("unchecked")
    private CriteriaBuilder applyScope() {
        ArgumentCaptor<Specification<WarrantyRequest>> filter = ArgumentCaptor.forClass(Specification.class);
        verify(warrantyRequestRepository).findAll(filter.capture(), any(Pageable.class));
        Root<WarrantyRequest> root = mock(Root.class, Answers.RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, Answers.RETURNS_DEEP_STUBS);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        filter.getValue().toPredicate(root, query, builder);
        return builder;
    }

    private void assertScopeRefused() {
        found();
        service.searchRequests(new WarrantyRequestFilter(), PageRequest.of(0, 20));

        assertError(this::applyScope, ErrorCode.RESOURCE_NOT_FOUND);
    }

    private static List<TransactionSynchronization> synchronizations() {
        return TransactionSynchronizationManager.getSynchronizations();
    }

    private static void commit() {
        for (TransactionSynchronization row : synchronizations()) {
            row.afterCommit();
            row.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        }
    }

    private WarrantyRequest savedRequest() {
        ArgumentCaptor<WarrantyRequest> saved = ArgumentCaptor.forClass(WarrantyRequest.class);
        verify(warrantyRequestRepository).save(saved.capture());
        return saved.getValue();
    }

    private Attachment savedFile() {
        ArgumentCaptor<Attachment> saved = ArgumentCaptor.forClass(Attachment.class);
        verify(attachmentRepository).save(saved.capture());
        return saved.getValue();
    }

    private static OrderItem item(Long id, RxOrder order, EyeSide... sides) {
        OrderItem item = OrderItem.builder().id(id).rxOrder(order).build();
        for (EyeSide side : sides) {
            item.addEye(OrderEye.builder().side(side).build());
        }
        return item;
    }

    private static Attachment stored(Long id, String mimeType) {
        return Attachment.builder().id(id).fileUrl("file-" + id).fileName("lens-" + id + ".jpg").mimeType(mimeType)
                .build();
    }

    private static MultipartFile photo() {
        return file("lens.jpg", "image/jpeg", 10);
    }

    private static MultipartFile file(String name, String contentType, int size) {
        return new MockMultipartFile("files", name, contentType, new byte[size]);
    }

    private static CreateWarrantyRequest newRequest(WarrantyEye eye, boolean oldLensReturn) {
        return new CreateWarrantyRequest(ORDER_ID, ITEM_ID, eye, " COATING ", " Coating peels off ", oldLensReturn);
    }

    /** An update opened on version 3; null = the field is not sent. */
    private static UpdateWarrantyRequest change(Long itemId, WarrantyEye eye, String defectGroup, String description,
            String note, List<Long> removeMediaIds) {
        return new UpdateWarrantyRequest(3, itemId, eye, defectGroup, description, note, removeMediaIds);
    }

    private static UpdateWarrantyRequest note(String note) {
        return change(null, null, null, null, note, null);
    }

    private static QcInspectClaimRequest inspection(WarrantyResult result, String rejectReason) {
        return QcInspectClaimRequest.builder().qcConclusion("Coating defect of the factory")
                .faultAttribution("FACTORY").agreedWithLabLeader(true).result(result).rejectReason(rejectReason)
                .version(3).build();
    }

    private static DeclineChargeableWarrantyRequest decline() {
        return new DeclineChargeableWarrantyRequest(3, " Price is too high ");
    }

    private static OrderStatus status(OrderStatusCode code) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).build();
    }

    private static OrderStatusHistory historyOf(OrderStatusCode code) {
        return OrderStatusHistory.builder().toStatus(status(code)).build();
    }

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }

    // ---------- checks ----------

    private AppException assertNotSubmitted(CreateWarrantyRequest request, ErrorCode code) {
        AppException error = assertError(() -> service.submitClaim(request, List.of(photo())), code);
        verify(warrantyRequestRepository, never()).save(any());
        return error;
    }

    private void assertFilesRefused(List<MultipartFile> files) {
        signInDealer();

        assertError(() -> service.submitClaim(newRequest(WarrantyEye.R, true), files), ErrorCode.BAD_REQUEST);
        verify(warrantyRequestRepository, never()).save(any());
    }

    private AppException assertNotUpdated(UpdateWarrantyRequest request, ErrorCode code) {
        AppException error = assertError(() -> service.updateRequest(REQUEST_ID, request, List.of()), code);
        verify(warrantyRequestRepository, never()).saveAndFlush(any());
        return error;
    }

    private void assertClarificationRefused(UpdateWarrantyRequest request) {
        signInDealer();
        accepted(WarrantyProcessingStatus.AWAITING_QC);

        assertNotUpdated(request, ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    private void assertCsUpdateRefused(UpdateWarrantyRequest request) {
        signInCs();

        assertNotUpdated(request, ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
    }

    private void assertLensNotRequested(Long requestId, ErrorCode code) {
        assertLensNotUpdated(() -> service.requestPhysicalLens(requestId, "Photo is not clear"), code);
    }

    private void assertLensNotUpdated(ThrowingCallable call, ErrorCode code) {
        assertError(call, code);
        verify(warrantyRequestRepository, never()).saveAndFlush(any());
    }

    private AppException assertNotInspected(QcInspectClaimRequest request, ErrorCode code) {
        AppException error = assertError(() -> service.qcInspectClaim(REQUEST_ID, request), code);
        assertThat(claim.getWarrantyResult()).isNull();
        return error;
    }

    private void assertNotDeclined(Long requestId, ErrorCode code) {
        assertError(() -> service.declineChargeableWarranty(requestId, decline()), code);
        verify(warrantyRequestRepository, never()).flush();
    }

    private void assertStartedOrderRefused(OrderStatusCode status) {
        signInCs();
        accepted(WarrantyProcessingStatus.CHARGEABLE);
        RxOrder started = warrantyOrder(201L, status);
        when(rxOrderRepository.findByWarrantyRequestIdForUpdate(REQUEST_ID)).thenReturn(List.of(started));

        assertNotDeclined(REQUEST_ID, ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CHARGEABLE);
        verifyNoInteractions(orderStateMachineService, labOrderService);
    }

    private static AppException assertError(ThrowingCallable call, ErrorCode code) {
        AppException[] error = new AppException[1];
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, thrown -> error[0] = thrown);
        assertThat(error[0].getErrorCode()).isEqualTo(code);
        return error[0];
    }
}
