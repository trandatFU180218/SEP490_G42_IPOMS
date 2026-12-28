package vn.ipoms.service.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.impl.RxOrderServiceImpl;

/**
 * UC-DE-01: who may submit an order for whom, and what is saved. The lens costs 1,000,000 a pair, the dealer has a
 * default discount of 10% and a credit limit of 10,000,000, the maximum discount is 20%.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RxOrderSubmitTest {

    private static final long USER_ID = 5L;
    private static final long DEALER_ID = 3L;
    private static final long BRANCH_ID = 21L;
    private static final long OTHER_BRANCH_ID = 22L;
    private static final long FOREIGN_BRANCH_ID = 99L;
    private static final long LENS_ID = 7L;

    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private OrderStatusRepository orderStatusRepository;
    @Mock private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private LensProductRepository lensProductRepository;
    @Mock private LensBlankConversionRepository conversionRepository;
    @Mock private TechnicalLimitRepository technicalLimitRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private ApprovalRequestRepository approvalRequestRepository;
    @Mock private CreditRequestRepository creditRequestRepository;
    @Mock private CreditCalculationService creditCalculationService;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private AttachmentRepository attachmentRepository;

    private final Dealer dealer = Dealer.builder().id(DEALER_ID).dealerCode("DL001").taxCode("0100000000")
            .status(DealerStatus.ACTIVE).defaultDiscountPct(new BigDecimal("10.00"))
            .creditLimit(money(10_000_000)).build();
    private final Employee sales = Employee.builder().id(31L).employeeCode("NV01").build();
    private RxOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = RxOrderServiceTestFactory.create(RxOrderServiceImpl.class, this);

        Mockito.when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        Mockito.when(branchRepository.existsByDealerIdAndStatus(DEALER_ID, ActiveStatus.ACTIVE)).thenReturn(true);
        branch(BRANCH_ID, "CN01");
        branch(OTHER_BRANCH_ID, "CN02");
        assigned(true);
        Mockito.when(employeeRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sales));

        LensProduct lens = LensProduct.builder().id(LENS_ID).lensType(LensType.builder().id(1L).code("SV").build())
                .refractiveIndex(RefractiveIndex.builder().id(2L).indexValue(new BigDecimal("1.56")).build())
                .retailPricePair(money(1_000_000)).retailPricePiece(money(600_000)).build();
        Mockito.when(lensProductRepository.findByIdAndStatus(LENS_ID, LensProductStatus.ACTIVE))
                .thenReturn(Optional.of(lens));
        Mockito.when(conversionRepository.countCurrentByLensId(LENS_ID)).thenReturn(1L);
        Mockito.when(technicalLimitRepository.findApplicable(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any())).thenReturn(List.of(TechnicalLimit.builder()
                .sphMin(new BigDecimal("-6.00")).sphMax(new BigDecimal("6.00")).cylMin(new BigDecimal("-4.00"))
                .cylMax(BigDecimal.ZERO).mcomp(new BigDecimal("8.00")).build()));

        parameter("MAX_DISCOUNT_PERCENT", "20");
        parameter("CREDIT_WARNING_PERCENT", "80");
        currentDebt(0);

        Mockito.when(orderStatusRepository.findById(OrderStatusCode.PENDING.getId())).thenReturn(Optional.of(
                OrderStatus.builder().id(OrderStatusCode.PENDING.getId()).code("PENDING").build()));
        Mockito.when(codeGeneratorService.nextPeriodSeq(CodeType.ORDER)).thenReturn("2612-0001");
        Mockito.when(approvalRequestRepository.save(ArgumentMatchers.any())).thenAnswer(call -> call.getArgument(0));
        Mockito.when(creditRequestRepository.save(ArgumentMatchers.any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("G1 [Normal]: Branch gửi đơn hợp lệ: Pending, có mã đơn, lưu giá, có lịch sử, không bị giữ")
    void branchSubmitsAValidOrder() {
        signInAsBranch();

        SubmitRxOrderResponse response = service.submit(request(null), null);

        RxOrder order = savedOrder();
        Assertions.assertThat(response.getOrderCode()).isEqualTo("DL001_CN01-2612-0001");
        Assertions.assertThat(response.getWarningCodes()).isEmpty();
        Assertions.assertThat(order.getOrderStatus().getId()).isEqualTo(OrderStatusCode.PENDING.getId());
        Assertions.assertThat(order.getOrderSource()).isEqualTo(OrderSource.BRANCH);
        Assertions.assertThat(order.getSubmittedAt()).isNotNull();
        Assertions.assertThat(order.getItems()).singleElement().satisfies(item ->
                Assertions.assertThat(item.getUnitPrice()).isEqualByComparingTo(money(1_000_000)));
        Assertions.assertThat(order.getRetailTotal()).isEqualByComparingTo(money(1_000_000));
        Assertions.assertThat(order.getTotalAmount()).isEqualByComparingTo(money(900_000));

        // No hold flag = the order is in the CS/Lab queue (GBR-CM-20).
        Assertions.assertThat(order.isHoldDiscount()).isFalse();
        Assertions.assertThat(order.isHoldCredit()).isFalse();
        Mockito.verifyNoInteractions(approvalRequestRepository, creditRequestRepository);

        ArgumentCaptor<OrderStatusHistory> history = ArgumentCaptor.forClass(OrderStatusHistory.class);
        Mockito.verify(orderStatusHistoryRepository).save(history.capture());
        Assertions.assertThat(history.getValue().getFromStatus()).isNull();
        Assertions.assertThat(history.getValue().getToStatus()).isSameAs(order.getOrderStatus());
    }

    @Test
    @DisplayName("G2 [Normal]: Sales gửi đơn: mã đơn có mã Sales; người tạo, đại lý, Sales lưu riêng")
    void salesSubmitsAValidOrder() {
        signInAsSales();

        service.submit(request(BRANCH_ID), null);

        RxOrder order = savedOrder();
        Assertions.assertThat(order.getOrderCode()).isEqualTo("DL001_CN01-NV01-2612-0001");
        Assertions.assertThat(order.getOrderSource()).isEqualTo(OrderSource.SALES);
        Assertions.assertThat(order.getCreatedBy()).isEqualTo(USER_ID);
        Assertions.assertThat(order.getDealer()).isSameAs(dealer);
        Assertions.assertThat(order.getSalesEmployee()).isSameAs(sales);
    }

    @Test
    @DisplayName("A5 [Abnormal]: Sales gửi đơn cho đại lý không được giao: 404, không lưu")
    void salesCannotOrderForAnotherDealer() {
        signInAsSales();
        assigned(false);

        assertRefused(request(BRANCH_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("A6 [Normal]: Head Office chọn một chi nhánh trong chuỗi: lưu đúng chi nhánh đó")
    void headOfficeOrdersForItsBranch() {
        signInAsHeadOffice();

        service.submit(request(OTHER_BRANCH_ID), null);

        Assertions.assertThat(savedOrder().getBranch().getId()).isEqualTo(OTHER_BRANCH_ID);
        Assertions.assertThat(savedOrder().getOrderSource()).isEqualTo(OrderSource.DEALER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEALER", "SALES"})
    @DisplayName("A7, A10 [Abnormal]: Chi nhánh không thuộc đại lý: 404, không lưu")
    void branchOutsideTheDealerIsRefused(String role) {
        signInAsHeadOfficeOrSales(role);

        assertRefused(request(FOREIGN_BRANCH_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("A9 [Abnormal]: Branch gửi chi nhánh khác: bỏ qua, đơn vẫn thuộc chi nhánh của tài khoản")
    void branchAccountIsFixedToItsOwnBranch() {
        signInAsBranch();

        service.submit(request(OTHER_BRANCH_ID), null);

        Assertions.assertThat(savedOrder().getBranch().getId()).isEqualTo(BRANCH_ID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEALER", "SALES"})
    @DisplayName("N2 [Abnormal]: Đại lý có chi nhánh mà không chọn chi nhánh nhận: lỗi ở branchId, không lưu")
    void receivingBranchIsRequired(String role) {
        signInAsHeadOfficeOrSales(role);

        AppException error = assertRefused(request(null), ErrorCode.VALIDATION_FAILED);

        Assertions.assertThat(error.getFieldErrors()).extracting(ErrorResponse.FieldViolation::field)
                .containsExactly("branchId");
    }

    @Test
    @DisplayName("A11 [Abnormal]: Đại lý không có MST: MSG-CM-05, không lưu")
    void dealerWithoutTaxCodeIsRefused() {
        signInAsBranch();
        dealer.setTaxCode(null);

        assertRefused(request(null), ErrorCode.DEALER_TAX_CODE_REQUIRED);
    }

    @Test
    @DisplayName("A13 [Abnormal]: Đại lý không còn active lúc gửi: bị từ chối, không lưu")
    void inactiveDealerIsRefused() {
        signInAsBranch();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertRefused(request(null), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("N4 [Abnormal]: Tệp đính kèm không phải ảnh: bị từ chối, không lưu")
    void attachmentMustBeAnImage() {
        signInAsBranch();
        var file = new MockMultipartFile("photos", "a.pdf", "application/pdf", new byte[] {1});

        assertRefused(() -> service.submit(request(null), List.of(file)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("E7 [Abnormal]: Dealer gửi kèm chiết khấu: bỏ qua, dùng mức mặc định của đại lý")
    void dealerDiscountIsIgnored() {
        signInAsHeadOffice();
        SubmitRxOrderRequest request = request(BRANCH_ID);
        request.setDiscountInput(DiscountInput.PERCENT);
        request.setDiscountPct(new BigDecimal("50"));

        service.submit(request, null);

        Assertions.assertThat(savedOrder().getDiscountPct()).isEqualByComparingTo("10.00");
        Assertions.assertThat(savedOrder().getTotalAmount()).isEqualByComparingTo(money(900_000));
    }

    @Test
    @DisplayName("F6 [Abnormal]: Chạm hạn mức mà chưa xác nhận: MSG-CM-34, không có đơn, không có yêu cầu duyệt")
    void reachingTheCreditLimitNeedsConfirmation() {
        signInAsBranch();
        currentDebt(9_100_000);

        assertRefused(request(null), ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
    }

    @Test
    @DisplayName("F8 [Abnormal]: Vượt cả chiết khấu và hạn mức: Pending, hai cờ giữ, hai yêu cầu duyệt")
    void discountAndCreditHoldsAreIndependent() {
        signInAsSales();
        currentDebt(9_500_000);
        SubmitRxOrderRequest request = request(BRANCH_ID);
        request.setDiscountPct(new BigDecimal("25"));
        request.setDiscountApprovalReason("Khách hàng lớn");
        request.setCreditApprovalConfirmed(true);

        SubmitRxOrderResponse response = service.submit(request, null);

        Assertions.assertThat(response.isHoldDiscount()).isTrue();
        Assertions.assertThat(response.isHoldCredit()).isTrue();
        RxOrder order = savedOrder();
        Assertions.assertThat(order.getOrderStatus().getId()).isEqualTo(OrderStatusCode.PENDING.getId());

        ArgumentCaptor<ApprovalRequest> discount = ArgumentCaptor.forClass(ApprovalRequest.class);
        Mockito.verify(approvalRequestRepository).save(discount.capture());
        Assertions.assertThat(discount.getValue().getRequestType()).isEqualTo(ApprovalRequestType.ORDER_DISCOUNT);
        Assertions.assertThat(discount.getValue().getRxOrder()).isSameAs(order);
        Assertions.assertThat(discount.getValue().getReason()).isEqualTo("Khách hàng lớn");

        ArgumentCaptor<CreditRequest> credit = ArgumentCaptor.forClass(CreditRequest.class);
        Mockito.verify(creditRequestRepository).save(credit.capture());
        Assertions.assertThat(credit.getValue().getRequestType()).isEqualTo(CreditRequestType.RELEASE_HELD_ORDER);
        Assertions.assertThat(credit.getValue().getRxOrder()).isSameAs(order);
    }

    @Test
    @DisplayName("N7 [Abnormal]: Chi nhánh của đại lý nhưng đã ngừng hoạt động: 404, không lưu")
    void inactiveBranchIsRefused() {
        signInAsHeadOffice();
        Branch inactive = Branch.builder().id(OTHER_BRANCH_ID).branchCode("CN02").dealer(dealer)
                .status(ActiveStatus.INACTIVE).build();
        Mockito.when(branchRepository.findByIdAndDealerId(OTHER_BRANCH_ID, DEALER_ID))
                .thenReturn(Optional.of(inactive));

        assertRefused(request(OTHER_BRANCH_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("G4 [Normal]: Đại lý gửi mã Sales hợp lệ: gắn Sales vào đơn, mã đơn không có mã Sales")
    void dealerAttachesAnActiveSales() {
        signInAsHeadOffice();
        Employee attached = salesWithCode(ActiveStatus.ACTIVE);
        SubmitRxOrderRequest request = request(BRANCH_ID);
        request.setSalesEmployeeCode("NV01");

        SubmitRxOrderResponse response = service.submit(request, null);

        Assertions.assertThat(response.getOrderCode()).isEqualTo("DL001_CN01-2612-0001");
        Assertions.assertThat(savedOrder().getSalesEmployee()).isSameAs(attached);
        Assertions.assertThat(savedOrder().getOrderSource()).isEqualTo(OrderSource.DEALER);
    }

    @Test
    @DisplayName("G5 [Abnormal]: Đại lý gửi mã Sales đã ngừng hoạt động: 404, không lưu")
    void inactiveSalesCodeIsRefused() {
        signInAsHeadOffice();
        salesWithCode(ActiveStatus.INACTIVE);
        SubmitRxOrderRequest request = request(BRANCH_ID);
        request.setSalesEmployeeCode("NV01");

        assertRefused(request, ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("G6 [Normal]: Đính kèm ảnh hợp lệ: ảnh được lưu cùng đơn")
    void imageIsSavedWithTheOrder() {
        signInAsBranch();
        var photo = new MockMultipartFile("photos", "frame.jpg", "image/jpeg", new byte[] {1});

        // Photos register a rollback hook, which needs the synchronization a real transaction opens.
        TransactionSynchronizationManager.initSynchronization();
        try {
            SubmitRxOrderResponse response = service.submit(request(null), List.of(photo));
            Assertions.assertThat(response.getOrderCode()).isEqualTo("DL001_CN01-2612-0001");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        ArgumentCaptor<Attachment> saved = ArgumentCaptor.forClass(Attachment.class);
        Mockito.verify(attachmentRepository).save(saved.capture());
        Assertions.assertThat(saved.getValue().getFileName()).isEqualTo("frame.jpg");
        Assertions.assertThat(saved.getValue().getMimeType()).isEqualTo("image/jpeg");
        Assertions.assertThat(saved.getValue().getFileSize()).isEqualTo(1);
        Assertions.assertThat(saved.getValue().getRxOrder()).isSameAs(savedOrder());
    }

    @Test
    @DisplayName("N8 [Abnormal]: Sales chạm hạn mức mà chưa xác nhận: MSG-CM-34 kèm số liệu công nợ, không lưu")
    void salesSeesTheCreditFiguresWhenConfirmationIsNeeded() {
        signInAsSales();
        currentDebt(9_500_000);

        AppException error = assertRefused(request(BRANCH_ID), ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);

        Assertions.assertThat(error.getDetails())
                .containsEntry("creditLimit", money(10_000_000))
                .containsEntry("currentDebt", money(9_500_000))
                .containsEntry("openOrders", BigDecimal.ZERO)
                .containsEntry("prepayment", BigDecimal.ZERO)
                .containsEntry("orderTotal", money(1_000_000))
                .containsEntry("creditUsedAfter", money(10_500_000));
    }

    private AppException assertRefused(SubmitRxOrderRequest request, ErrorCode expected) {
        return assertRefused(() -> service.submit(request, null), expected);
    }

    /** Refused with this code, and nothing is saved. */
    private AppException assertRefused(ThrowingCallable call, ErrorCode expected) {
        AppException error = Assertions.catchThrowableOfType(call, AppException.class);

        Assertions.assertThat(error).isNotNull();
        Assertions.assertThat(error.getErrorCode()).isEqualTo(expected);
        Mockito.verify(rxOrderRepository, Mockito.never()).save(ArgumentMatchers.any());
        Mockito.verifyNoInteractions(orderStatusHistoryRepository, approvalRequestRepository,
                creditRequestRepository, codeGeneratorService);
        return error;
    }

    private RxOrder savedOrder() {
        ArgumentCaptor<RxOrder> order = ArgumentCaptor.forClass(RxOrder.class);
        Mockito.verify(rxOrderRepository).save(order.capture());
        return order.getValue();
    }

    private void branch(long id, String code) {
        Branch branch = Branch.builder().id(id).branchCode(code).dealer(dealer).status(ActiveStatus.ACTIVE).build();
        Mockito.when(branchRepository.findByIdAndDealerId(id, DEALER_ID)).thenReturn(Optional.of(branch));
    }

    /** Employee NV01 with the SALES role, found by the code the dealer sends. */
    private Employee salesWithCode(ActiveStatus status) {
        UserRole role = UserRole.builder().role(Role.builder().code("SALES").build()).build();
        Employee employee = Employee.builder().id(31L).employeeCode("NV01").status(status)
                .user(User.builder().userRoles(Set.of(role)).build()).build();
        Mockito.when(employeeRepository.findByEmployeeCode("NV01")).thenReturn(Optional.of(employee));
        return employee;
    }

    private void assigned(boolean assigned) {
        Mockito.when(salesAssignmentRepository
                .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, USER_ID)).thenReturn(assigned);
    }

    private void parameter(String key, String value) {
        Mockito.when(systemParameterRepository.findByParamKey(key))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue(value).build()));
    }

    private void currentDebt(long amount) {
        Mockito.when(creditCalculationService.calculate(DEALER_ID, false)).thenReturn(CreditStatusResponse.builder()
                .currentDebt(money(amount)).openOrders(BigDecimal.ZERO).prepayment(BigDecimal.ZERO)
                .overdueAmount(BigDecimal.ZERO).build());
    }

    private static SubmitRxOrderRequest request(Long branchId) {
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(LENS_ID);
        line.setEyes(List.of(eye(EyeSide.R), eye(EyeSide.L)));

        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setDealerId(DEALER_ID);
        request.setBranchId(branchId);
        request.setItems(List.of(line));
        return request;
    }

    private static OrderEyeRequest eye(EyeSide side) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(side);
        eye.setQuantity(1);
        eye.setSph(new BigDecimal("-1.00"));
        eye.setCyl(BigDecimal.ZERO);
        return eye;
    }

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }

    private static void signInAsHeadOfficeOrSales(String role) {
        if ("SALES".equals(role)) {
            signInAsSales();
        } else {
            signInAsHeadOffice();
        }
    }

    private static void signInAsSales() {
        signIn("SALES", null, null);
    }

    private static void signInAsHeadOffice() {
        signIn("DEALER", DEALER_ID, null);
    }

    private static void signInAsBranch() {
        signIn("BRANCH", DEALER_ID, BRANCH_ID);
    }

    private static void signIn(String role, Long dealerId, Long branchId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(USER_ID).username("user").dealerId(dealerId).branchId(branchId)
                .authorities(authorities).build();
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
