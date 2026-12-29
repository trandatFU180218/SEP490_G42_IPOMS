package vn.ipoms.service.dealer;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import vn.ipoms.audit.DealerAuditHistoryReader;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.CreateBranchRequest;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.request.dealer.ReassignSalesRequest;
import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.dealer.CreditStatusResponse.CreditStatus;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerDetailResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.DealerSpecification;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.account.UserAccountService;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.dealer.impl.DealerServiceImpl;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.DateTimeUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of DealerServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class DealerServiceImplTest {

    private static final Long DEALER_ID = 7L;
    private static final Long BRANCH_ID = 9L;
    private static final Long SALES_ID = 5L;
    private static final Long ACCOUNTANT_ID = 40L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 9, 0);

    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Spy private DealerMapper dealerMapper = Mappers.getMapper(DealerMapper.class);
    @Mock private RxOrderService rxOrderService;
    @Mock private SystemParameterService systemParameterService;
    @Mock private UserAccountService userAccountService;
    @Mock private MessageSource messageSource;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private ApprovalRequestService approvalRequestService;
    @Mock private PlatformTransactionManager transactionManager;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private CreditCalculationService creditCalculationService;
    @Mock private DealerAuditHistoryReader dealerAuditHistoryReader;

    @InjectMocks private DealerServiceImpl service;

    private Dealer dealer;
    private Branch branch;
    private User headOffice;
    private User branchUser;
    private Employee sales;
    private MockedStatic<DateTimeUtils> clock;

    @BeforeEach
    void setUp() {
        clock = Mockito.mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);
        headOffice = User.builder().id(1L).username("TMP00001").status(UserAccountStatus.ACTIVE)
                .passwordHash("old-hash").mustChangePassword(true).build();
        branchUser = User.builder().id(2L).username("branch-7-CN-01").status(UserAccountStatus.ACTIVE)
                .passwordHash("old-hash").mustChangePassword(true).build();
        dealer = Dealer.builder().id(DEALER_ID).dealerCode("TMP00001").codeStatus(DealerCodeStatus.TO_VERIFY)
                .name("Sao Mai Optical").taxCode("0100000001").phone("0900000001").email("saomai@ipoms.vn")
                .status(DealerStatus.ACTIVE).headOfficeUser(headOffice).createdBy(SALES_ID).version(1)
                .defaultDiscountPct(new BigDecimal("45")).creditLimit(money(10_000_000)).paymentTermDays(30)
                .debtNote("Pays late").build();
        branch = Branch.builder().id(BRANCH_ID).dealer(dealer).branchCode("CN-01").name("Sao Mai Branch 1")
                .address("1 Le Loi").user(branchUser).status(ActiveStatus.ACTIVE).build();
        sales = Employee.builder().id(50L).employeeCode("NV05").fullName("Nguyen An")
                .user(User.builder().id(SALES_ID).username("sales01").build()).build();

        lenient().when(dealerRepository.findById(DEALER_ID)).thenReturn(Optional.of(dealer));
        lenient().when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        lenient().when(dealerRepository.existsById(DEALER_ID)).thenReturn(true);
        lenient().when(dealerRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(dealerRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(branchRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(salesAssignmentRepository
                .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_ID)).thenReturn(true);
        lenient().when(creditCalculationService.calculate(anyLong(), anyBoolean()))
                .thenReturn(CreditStatusResponse.builder().dealerId(DEALER_ID).build());
        lenient().when(systemParameterService.getRequiredDecimal("MIN_CREDIT_LIMIT")).thenReturn(money(5_000_000));
        lenient().when(systemParameterService.getRequiredDecimal("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(new BigDecimal("30"));
        lenient().when(systemParameterService.getRequiredDecimal("MAX_DISCOUNT_PERCENT"))
                .thenReturn(new BigDecimal("50"));
        lenient().when(messageSource.getMessage(anyString(), any(), any())).thenAnswer(call -> {
            Object[] args = call.getArgument(1);
            return args[0] + " \u201c" + args[1] + "\u201d already exists.";
        });
        lenient().when(passwordEncoder.encode(anyString())).thenAnswer(call -> "hash of " + call.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        clock.close();
        SecurityContextHolder.clearContext();
    }

    // ---------- getDealers ----------

    @Test
    @DisplayName("UTC001 getDealers: Accountant sees every dealer with its figures")
    void listsTheDealersWithTheirFigures() {
        signInAccountant();
        listed();

        PageResponse<DealerResponse> page = service.getDealers(new DealerFilter(), PageRequest.of(0, 20));

        assertThat(codes(page)).containsExactly("A001", "b002");
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(page.last()).isTrue();
        DealerResponse first = page.content().get(0);
        assertThat(first.getCurrentDebt()).isEqualByComparingTo("1000000");
        assertThat(first.getCreditUsed()).isEqualByComparingTo("1000000");
        assertThat(first.getCreditStatus()).isEqualTo(CreditStatus.NORMAL);
        assertThat(first.getBranchCount()).isEqualTo(3);
        assertThat(first.getSalesEmployeeCode()).isEqualTo("NV05");
        assertThat(first.getSalesName()).isEqualTo("Nguyen An");
        assertThat(first.getDebtNote()).isNull();
        assertThat(first.getHistory()).isNull();
        assertThat(page.content().get(1).getBranchCount()).isZero();
        assertThat(page.content().get(1).getSalesName()).isNull();
    }

    @Test
    @DisplayName("UTC002 getDealers: Sales sees only the assigned dealers")
    void listsTheAssignedDealersOfASales() {
        signInSales();
        listed();
        try (var specification = Mockito.mockStatic(DealerSpecification.class, Mockito.CALLS_REAL_METHODS)) {
            assertThat(codes(service.getDealers(new DealerFilter(), PageRequest.of(0, 20)))).hasSize(2);

            specification.verify(() -> DealerSpecification.assignedToSalesUser(SALES_ID));
        }
    }

    @Test
    @DisplayName("UTC003 getDealers: filter by credit status")
    void filtersByCreditStatus() {
        signInAccountant();
        listed();
        DealerFilter filter = new DealerFilter();
        filter.setCreditStatus(CreditStatus.NEAR_LIMIT);

        assertThat(codes(service.getDealers(filter, PageRequest.of(0, 20)))).containsExactly("b002");
    }

    @Test
    @DisplayName("UTC004 getDealers: only dealers with overdue orders")
    void filtersOverdueDealers() {
        signInAccountant();
        listed();
        DealerFilter filter = new DealerFilter();
        filter.setOverdueOnly(true);

        assertThat(codes(service.getDealers(filter, PageRequest.of(0, 20)))).containsExactly("b002");
    }

    @Test
    @DisplayName("UTC005 getDealers: only dealers with orders due soon")
    void filtersDueSoonDealers() {
        signInAccountant();
        listed();
        DealerFilter filter = new DealerFilter();
        filter.setDueSoonOnly(true);

        assertThat(codes(service.getDealers(filter, PageRequest.of(0, 20)))).containsExactly("b002");
    }

    @Test
    @DisplayName("UTC006 getDealers: every sortable column, descending")
    void sortsByEveryColumn() {
        signInAccountant();
        listed();

        for (String column : List.of("dealerCode", "name", "createdAt", "creditLimit", "currentDebt", "creditUsed",
                "availableCredit", "status", "openOrders", "creditStatus", "overdueAmount")) {
            var ascending = service.getDealers(new DealerFilter(), PageRequest.of(0, 20, Sort.by(column)));
            var descending = service.getDealers(new DealerFilter(),
                    PageRequest.of(0, 20, Sort.by(column).descending()));

            assertThat(codes(ascending)).as(column).containsExactly("A001", "b002");
            assertThat(codes(descending)).as(column).containsExactly("b002", "A001");
        }
    }

    @Test
    @DisplayName("UTC007 getDealers: sort by Sales, dealer without a Sales is last")
    void sortsBySalesName() {
        signInAccountant();
        listed();

        var page = service.getDealers(new DealerFilter(), PageRequest.of(0, 20, Sort.by("salesName")));

        assertThat(codes(page)).containsExactly("A001", "b002");
    }

    @Test
    @DisplayName("UTC008 getDealers: first page of size 1")
    void returnsTheFirstPage() {
        signInAccountant();
        listed();

        var page = service.getDealers(new DealerFilter(), PageRequest.of(0, 1));

        assertThat(codes(page)).containsExactly("A001");
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.last()).isFalse();
    }

    @Test
    @DisplayName("UTC009 getDealers: page after the last one")
    void returnsAnEmptyPageAfterTheLastOne() {
        signInAccountant();
        listed();

        var page = service.getDealers(new DealerFilter(), PageRequest.of(5, 20));

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.last()).isTrue();
    }

    @Test
    @DisplayName("UTC010 getDealers: no dealer matches")
    void listsNoDealer() {
        signInAccountant();
        when(dealerRepository.findAll(any(Specification.class))).thenReturn(List.of());

        var page = service.getDealers(new DealerFilter(), PageRequest.of(0, 20));

        assertThat(page.content()).isEmpty();
        assertThat(page.totalPages()).isZero();
        verifyNoInteractions(branchRepository, salesAssignmentRepository);
    }

    @Test
    @DisplayName("UTC011 getDealers: unsupported sort column")
    void refusesAnUnknownSortColumn() {
        signInAccountant();
        listed();

        assertError(() -> service.getDealers(new DealerFilter(), PageRequest.of(0, 20, Sort.by("taxCode"))),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC012 getDealers: dealer account")
    void refusesADealerAccount() {
        signInDealer();

        assertError(() -> service.getDealers(new DealerFilter(), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC013 getDealers: Sales session without a user id")
    void refusesASalesWithoutUserId() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "sales01", null, List.of(new SimpleGrantedAuthority("ROLE_SALES"))));

        assertError(() -> service.getDealers(new DealerFilter(), PageRequest.of(0, 20)), ErrorCode.UNAUTHORIZED);
    }

    // ---------- getDealerDetail ----------

    @Test
    @DisplayName("UTC014 getDealerDetail: assigned dealer")
    void showsTheDealerDetail() {
        signInSales();
        when(dealerRepository.findWithHeadOfficeUserById(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(salesAssignmentRepository.findCurrentActiveSales(DEALER_ID)).thenReturn(Optional.of(sales));
        when(userAccountService.findUsernameById(SALES_ID)).thenReturn(Optional.of("sales01"));

        DealerDetailResponse detail = service.getDealerDetail(DEALER_ID);

        assertThat(detail.dealerName()).isEqualTo("Sao Mai Optical");
        assertThat(detail.discountPercent()).isEqualByComparingTo("45");
        assertThat(detail.loginLocked()).isFalse();
        assertThat(detail.salesName()).isEqualTo("Nguyen An");
        assertThat(detail.createdBy()).isEqualTo("sales01");
    }

    @Test
    @DisplayName("UTC015 getDealerDetail: locked login, no active Sales and no creator")
    void showsALockedDealer() {
        signInSales();
        headOffice.setStatus(UserAccountStatus.LOCKED);
        dealer.setCreatedBy(null);
        when(dealerRepository.findWithHeadOfficeUserById(DEALER_ID)).thenReturn(Optional.of(dealer));

        DealerDetailResponse detail = service.getDealerDetail(DEALER_ID);

        assertThat(detail.loginLocked()).isTrue();
        assertThat(detail.salesName()).isNull();
        assertThat(detail.createdBy()).isNull();
    }

    @Test
    @DisplayName("UTC016 getDealerDetail: dealer no longer exists")
    void detailNeedsADealer() {
        signInSales();

        assertError(() -> service.getDealerDetail(DEALER_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- requireAssignedDealer ----------

    @Test
    @DisplayName("UTC017 requireAssignedDealer: assigned dealer")
    void acceptsAnAssignedDealer() {
        signInSales();

        service.requireAssignedDealer(DEALER_ID);

        verify(salesAssignmentRepository)
                .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_ID);
    }

    @Test
    @DisplayName("UTC018 requireAssignedDealer: dealer of another Sales")
    void refusesADealerOfAnotherSales() {
        signInSales();

        assertError(() -> service.requireAssignedDealer(8L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC019 requireAssignedDealer: user is not a Sales")
    void assignmentNeedsASales() {
        signInAccountant();

        assertError(() -> service.requireAssignedDealer(DEALER_ID), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC020 requireAssignedDealer: Sales role on an account of a dealer")
    void assignmentRefusesADealerScope() {
        signIn(SALES_ID, DEALER_ID, null, "ROLE_SALES");

        assertError(() -> service.requireAssignedDealer(DEALER_ID), ErrorCode.FORBIDDEN);
    }

    // ---------- requireActiveAssignedDealerForUpdate ----------

    @Test
    @DisplayName("UTC021 requireActiveAssignedDealerForUpdate: active assigned dealer")
    void locksAnActiveDealer() {
        signInSales();

        assertThat(service.requireActiveAssignedDealerForUpdate(DEALER_ID)).isSameAs(dealer);
    }

    @Test
    @DisplayName("UTC022 requireActiveAssignedDealerForUpdate: dealer does not exist")
    void lockingNeedsADealer() {
        signInSales();

        assertError(() -> service.requireActiveAssignedDealerForUpdate(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC023 requireActiveAssignedDealerForUpdate: dealer is not active")
    void lockingRefusesAnInactiveDealer() {
        signInSales();
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);

        assertError(() -> service.requireActiveAssignedDealerForUpdate(DEALER_ID), ErrorCode.FORBIDDEN);
    }

    // ---------- createDealer ----------

    @Test
    @DisplayName("UTC024 createDealer: discount equal to the maximum, dealer is active at once")
    void createsAnActiveDealer() {
        signInSales();
        newDealerAccount(false);

        CreatedAccountResponse<DealerCreatedResponse> created = service.createDealer(dealerRequest("50", null));

        assertThat(created.record().dealerCode()).isEqualTo("TMP00002");
        assertThat(created.record().email()).isEqualTo("new@ipoms.vn");
        assertThat(created.record().status()).isEqualTo(DealerStatus.ACTIVE);
        assertThat(created.emailSent()).isFalse();
        assertThat(created.temporaryPassword()).hasSize(32);
        Dealer saved = savedDealer();
        assertThat(saved.getName()).isEqualTo("New Optical");
        assertThat(saved.getCodeStatus()).isEqualTo(DealerCodeStatus.TO_VERIFY);
        assertThat(saved.getCreditLimit()).isEqualByComparingTo("5000000");
        assertThat(saved.getCreatedBy()).isEqualTo(SALES_ID);
        SalesAssignment assignment = savedAssignments().get(0);
        assertThat(assignment.getSalesEmployee()).isSameAs(sales);
        assertThat(assignment.getStartAt()).isEqualTo(NOW);
        verifyNoInteractions(approvalRequestService);
    }

    @Test
    @DisplayName("UTC025 createDealer: discount above the maximum waits for the Director")
    void createsAPendingDealer() {
        signInSales();
        newDealerAccount(true);

        CreatedAccountResponse<DealerCreatedResponse> created =
                service.createDealer(dealerRequest("50.01", " Large chain "));

        assertThat(created.record().status()).isEqualTo(DealerStatus.PENDING_APPROVAL);
        assertThat(created.temporaryPassword()).isNull();
        Dealer saved = savedDealer();
        verify(approvalRequestService).requestNewDealerTerms(saved, new BigDecimal("50.01"),
                new BigDecimal("50"), "Large chain", sales.getUser());
    }

    @Test
    @DisplayName("UTC026 createDealer: discount above the maximum without a reason")
    void pendingDealerNeedsAReason() {
        signInSales();
        when(userAccountService.findActiveEmployeeByUserId(SALES_ID)).thenReturn(Optional.of(sales));

        assertError(() -> service.createDealer(dealerRequest("60", null)),
                ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
        verify(dealerRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC027 createDealer: discount above the maximum with a blank reason")
    void pendingDealerRefusesABlankReason() {
        signInSales();
        when(userAccountService.findActiveEmployeeByUserId(SALES_ID)).thenReturn(Optional.of(sales));

        assertError(() -> service.createDealer(dealerRequest("60", "  ")),
                ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
        verify(dealerRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC028 createDealer: tax code, phone and email of an existing dealer")
    void refusesASimilarDealer() {
        signInSales();
        when(dealerRepository.findByTaxCode("0200000002")).thenReturn(Optional.of(dealer));
        when(dealerRepository.findFirstByPhoneOrderByIdAsc("0900000002")).thenReturn(Optional.of(dealer));
        when(userRepository.findByEmailIgnoreCase("new@ipoms.vn")).thenReturn(Optional.of(headOffice));

        AppException error = assertError(() -> service.createDealer(dealerRequest("45", null)),
                ErrorCode.SIMILAR_DEALER);

        assertThat(error.getArgs()).containsExactly("TMP00001");
        assertThat(error.getFieldErrors()).containsExactly(
                new ErrorResponse.FieldViolation("taxCode", "Tax code \u201c0200000002\u201d already exists."),
                new ErrorResponse.FieldViolation("phone", "Phone \u201c0900000002\u201d already exists."),
                new ErrorResponse.FieldViolation("email", "Email \u201cnew@ipoms.vn\u201d already exists."));
        verify(dealerRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC029 createDealer: phone of an existing dealer")
    void refusesAnExistingPhone() {
        signInSales();
        when(dealerRepository.findFirstByPhoneOrderByIdAsc("0900000002")).thenReturn(Optional.of(dealer));

        AppException error = assertError(() -> service.createDealer(dealerRequest("45", null)),
                ErrorCode.SIMILAR_DEALER);

        assertThat(error.getFieldErrors()).extracting(ErrorResponse.FieldViolation::field).containsExactly("phone");
    }

    @Test
    @DisplayName("UTC030 createDealer: email of a dealer login")
    void refusesTheEmailOfADealer() {
        signInSales();
        when(userRepository.findByEmailIgnoreCase("new@ipoms.vn")).thenReturn(Optional.of(headOffice));
        when(dealerRepository.findByHeadOfficeUserId(1L)).thenReturn(Optional.of(dealer));

        AppException error = assertError(() -> service.createDealer(dealerRequest("45", null)),
                ErrorCode.SIMILAR_DEALER);

        assertThat(error.getArgs()).containsExactly("TMP00001");
    }

    @Test
    @DisplayName("UTC031 createDealer: email of an account that is not a dealer")
    void refusesTheEmailOfAnotherAccount() {
        signInSales();
        when(userRepository.findByEmailIgnoreCase("new@ipoms.vn"))
                .thenReturn(Optional.of(User.builder().id(20L).build()));

        AppException error = assertError(() -> service.createDealer(dealerRequest("45", null)),
                ErrorCode.DUPLICATE_RESOURCE);

        assertThat(error.getArgs()).containsExactly("Email", "new@ipoms.vn");
    }

    @Test
    @DisplayName("UTC032 createDealer: user is not a Sales")
    void creatingADealerNeedsASales() {
        signInAccountant();

        assertError(() -> service.createDealer(dealerRequest("45", null)), ErrorCode.FORBIDDEN);
        verifyNoInteractions(transactionManager);
    }

    @Test
    @DisplayName("UTC033 createDealer: Sales has no active employee record")
    void creatingADealerNeedsAnActiveEmployee() {
        signInSales();

        assertError(() -> service.createDealer(dealerRequest("45", null)), ErrorCode.FORBIDDEN);
        verify(dealerRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC034 createDealer: temporary password is not printed in logs")
    void dealerResultHidesThePassword() throws Exception {
        assertThat(resultText("DealerCreationResult", DealerCreatedResponse.class))
                .isEqualTo("DealerCreationResult[temporaryPassword=redacted]");
    }

    // ---------- createBranch ----------

    @Test
    @DisplayName("UTC035 createBranch: branch of an active dealer gets the next code")
    void createsABranch() {
        signInSales();
        when(branchRepository.findBranchCodesByDealerId(DEALER_ID)).thenReturn(List.of("CN-01", "cn7", "HQ"));
        when(userAccountService.createBranchAccount(eq("branch-7-CN-08"), eq("branch@ipoms.vn"), eq("0900000003"),
                anyString(), eq(false), eq(SALES_ID))).thenReturn(branchUser);

        CreatedAccountResponse<BranchListItemResponse> created = service.createBranch(branchRequest(DEALER_ID));

        assertThat(created.record().getBranchCode()).isEqualTo("CN-08");
        assertThat(created.record().getBranchName()).isEqualTo("Sao Mai Branch 2");
        assertThat(created.record().getDeliveryAddress()).isEqualTo("2 Le Loi");
        assertThat(created.record().getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        assertThat(created.emailSent()).isFalse();
        assertThat(created.temporaryPassword()).hasSize(32);
    }

    @Test
    @DisplayName("UTC036 createBranch: first branch of a dealer waiting for approval")
    void createsABranchOfAPendingDealer() {
        signInSales();
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        when(userAccountService.createBranchAccount(eq("branch-7-CN-01"), anyString(), anyString(), anyString(),
                eq(true), eq(SALES_ID))).thenReturn(branchUser);

        CreatedAccountResponse<BranchListItemResponse> created = service.createBranch(branchRequest(DEALER_ID));

        assertThat(created.record().getBranchCode()).isEqualTo("CN-01");
        assertThat(created.temporaryPassword()).isNull();
    }

    @Test
    @DisplayName("UTC037 createBranch: no branch code left")
    void refusesABranchAfterTheLastCode() {
        signInSales();
        when(branchRepository.findBranchCodesByDealerId(DEALER_ID)).thenReturn(List.of("CN-9999999"));

        assertError(() -> service.createBranch(branchRequest(DEALER_ID)), ErrorCode.INTERNAL_ERROR);
        verify(branchRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC038 createBranch: branch name and email already used")
    void refusesADuplicateBranch() {
        signInSales();
        when(branchRepository.existsByDealerIdAndNameIgnoreCase(DEALER_ID, "Sao Mai Branch 2")).thenReturn(true);
        when(userAccountService.existsByEmail("branch@ipoms.vn")).thenReturn(true);

        AppException error = assertError(() -> service.createBranch(branchRequest(DEALER_ID)),
                ErrorCode.DUPLICATE_RESOURCE);

        assertThat(error.getFieldErrors()).containsExactly(
                new ErrorResponse.FieldViolation("branchName",
                        "Branch name \u201cSao Mai Branch 2\u201d already exists."),
                new ErrorResponse.FieldViolation("email", "Email \u201cbranch@ipoms.vn\u201d already exists."));
        verify(branchRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC039 createBranch: dealer is inactive")
    void refusesABranchOfAnInactiveDealer() {
        signInSales();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertError(() -> service.createBranch(branchRequest(DEALER_ID)), ErrorCode.DEALER_STATUS_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC040 createBranch: dealer does not exist")
    void branchNeedsADealer() {
        signInSales();

        assertError(() -> service.createBranch(branchRequest(999L)), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC041 createBranch: dealer of another Sales")
    void refusesABranchOfAnotherSales() {
        signIn(6L, null, null, "ROLE_SALES");

        assertError(() -> service.createBranch(branchRequest(DEALER_ID)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC042 createBranch: user is not a Sales")
    void creatingABranchNeedsASales() {
        signInAccountant();

        assertError(() -> service.createBranch(branchRequest(DEALER_ID)), ErrorCode.FORBIDDEN);
        verifyNoInteractions(transactionManager);
    }

    @Test
    @DisplayName("UTC043 createBranch: Sales role on an account of a dealer")
    void creatingABranchRefusesADealerScope() {
        signIn(SALES_ID, DEALER_ID, null, "ROLE_SALES");

        assertError(() -> service.createBranch(branchRequest(DEALER_ID)), ErrorCode.FORBIDDEN);
        verifyNoInteractions(transactionManager);
    }

    @Test
    @DisplayName("UTC044 createBranch: temporary password is not printed in logs")
    void branchResultHidesThePassword() throws Exception {
        assertThat(resultText("BranchCreationResult", BranchListItemResponse.class))
                .isEqualTo("BranchCreationResult[temporaryPassword=redacted]");
    }

    // ---------- issueDealerTemporaryPassword ----------

    @Test
    @DisplayName("UTC045 issueDealerTemporaryPassword: new password of a login that was never used")
    void issuesADealerPassword() {
        signInSales();
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(headOffice));

        CreatedAccountResponse<DealerCreatedResponse> issued = service.issueDealerTemporaryPassword(DEALER_ID);

        assertThat(issued.record().id()).isEqualTo(DEALER_ID);
        assertThat(issued.temporaryPassword()).hasSize(32);
        assertThat(headOffice.getPasswordHash()).isEqualTo("hash of " + issued.temporaryPassword());
        assertThat(headOffice.getAuthValidAfter()).isEqualTo(NOW.plusSeconds(1));
    }

    @Test
    @DisplayName("UTC046 issueDealerTemporaryPassword: password was already changed by the dealer")
    void refusesAUsedDealerLogin() {
        signInSales();
        headOffice.setMustChangePassword(false);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(headOffice));

        assertError(() -> service.issueDealerTemporaryPassword(DEALER_ID), ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        assertThat(headOffice.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    @DisplayName("UTC047 issueDealerTemporaryPassword: login is locked")
    void refusesALockedDealerLogin() {
        signInSales();
        headOffice.setStatus(UserAccountStatus.LOCKED);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(headOffice));

        assertError(() -> service.issueDealerTemporaryPassword(DEALER_ID), ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        assertThat(headOffice.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    @DisplayName("UTC048 issueDealerTemporaryPassword: login does not exist")
    void issuingNeedsALogin() {
        signInSales();

        assertError(() -> service.issueDealerTemporaryPassword(DEALER_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- issueBranchTemporaryPassword ----------

    @Test
    @DisplayName("UTC049 issueBranchTemporaryPassword: new password of a branch login")
    void issuesABranchPassword() {
        signInSales();
        when(branchRepository.findById(BRANCH_ID)).thenReturn(Optional.of(branch));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(branchUser));

        CreatedAccountResponse<BranchListItemResponse> issued = service.issueBranchTemporaryPassword(BRANCH_ID);

        assertThat(issued.record().getBranchCode()).isEqualTo("CN-01");
        assertThat(issued.record().getLoginUsername()).isEqualTo("branch-7-CN-01");
        assertThat(branchUser.getPasswordHash()).isEqualTo("hash of " + issued.temporaryPassword());
    }

    @Test
    @DisplayName("UTC050 issueBranchTemporaryPassword: branch does not exist")
    void issuingNeedsABranch() {
        signInSales();

        assertError(() -> service.issueBranchTemporaryPassword(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getCreationDefaults ----------

    @Test
    @DisplayName("UTC051 getCreationDefaults: default values of the dealer form")
    void showsTheCreationDefaults() {
        signInSales();
        when(codeGeneratorService.previewTemporaryDealerCode()).thenReturn("TMP00002");

        assertThat(service.getCreationDefaults()).isEqualTo(new DealerCreationDefaultsResponse(
                "TMP00002", money(5_000_000), 30, new BigDecimal("50")));
    }

    @Test
    @DisplayName("UTC052 getCreationDefaults: user is not a Sales")
    void defaultsNeedASales() {
        signInAccountant();

        assertError(() -> service.getCreationDefaults(), ErrorCode.FORBIDDEN);
    }

    // ---------- getBranches ----------

    @Test
    @DisplayName("UTC053 getBranches: active branches of an assigned dealer")
    void listsTheActiveBranches() {
        signInSales();
        when(branchRepository.findByDealerIdAndStatusOrderByBranchCodeAsc(DEALER_ID, ActiveStatus.ACTIVE))
                .thenReturn(List.of(branch));

        assertThat(service.getBranches(DEALER_ID)).extracting(BranchResponse::getBranchCode)
                .containsExactly("CN-01");
    }

    @Test
    @DisplayName("UTC054 getBranches: branch account sees only its own branch")
    void listsTheOwnBranch() {
        signInBranch();
        when(branchRepository.findByIdAndDealerId(BRANCH_ID, DEALER_ID)).thenReturn(Optional.of(branch));

        assertThat(service.getBranches(DEALER_ID)).extracting(BranchResponse::getId).containsExactly(BRANCH_ID);
    }

    @Test
    @DisplayName("UTC055 getBranches: own branch is inactive")
    void refusesAnInactiveOwnBranch() {
        signInBranch();
        branch.setStatus(ActiveStatus.INACTIVE);
        when(branchRepository.findByIdAndDealerId(BRANCH_ID, DEALER_ID)).thenReturn(Optional.of(branch));

        assertError(() -> service.getBranches(DEALER_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC056 getBranches: dealer account asks for another dealer")
    void refusesTheBranchesOfAnotherDealer() {
        signInDealer();

        assertError(() -> service.getBranches(8L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getBranchPage ----------

    @Test
    @DisplayName("UTC057 getBranchPage: dealer account lists its own branches, default order")
    void listsTheBranchesOfTheOwnDealer() {
        signInDealer();
        branchesFound();

        var page = service.getBranchPage(branchFilter(8L), PageRequest.of(0, 20));

        assertThat(page.content()).extracting(BranchListItemResponse::getBranchName)
                .containsExactly("Sao Mai Branch 1");
        assertThat(usedSort()).isEqualTo(Sort.by("branchCode", "id"));
        verify(dealerRepository).findById(DEALER_ID);
    }

    @Test
    @DisplayName("UTC058 getBranchPage: Sales sorts by the displayed columns")
    void sortsTheBranches() {
        signInSales();
        branchesFound();

        service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20,
                Sort.by("branchName", "deliveryAddress", "branchCode", "receiverName", "phone", "email", "status")));

        assertThat(usedSort()).isEqualTo(
                Sort.by("name", "address", "branchCode", "receiverName", "phone", "email", "status", "id"));
    }

    @Test
    @DisplayName("UTC059 getBranchPage: Accountant reads any dealer")
    void accountantListsTheBranchesOfAnyDealer() {
        signInAccountant();
        branchesFound();

        assertThat(service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20)).content()).hasSize(1);
    }

    @Test
    @DisplayName("UTC060 getBranchPage: Director reads any dealer")
    void directorListsTheBranchesOfAnyDealer() {
        signIn(30L, null, null, "ROLE_DIRECTOR");
        branchesFound();

        assertThat(service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20)).content()).hasSize(1);
    }

    @Test
    @DisplayName("UTC061 getBranchPage: unsupported sort column")
    void refusesAnUnknownBranchSort() {
        signInSales();

        assertError(() -> service.getBranchPage(branchFilter(DEALER_ID),
                PageRequest.of(0, 20, Sort.by("createdAt"))), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC062 getBranchPage: branch account")
    void refusesABranchAccount() {
        signInBranch();

        assertError(() -> service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC063 getBranchPage: dealer role on an account of a branch")
    void refusesABranchScope() {
        signIn(2L, DEALER_ID, BRANCH_ID, "ROLE_DEALER");

        assertError(() -> service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC064 getBranchPage: dealer role without a dealer")
    void refusesADealerRoleWithoutDealer() {
        signIn(1L, null, null, "ROLE_DEALER");

        assertError(() -> service.getBranchPage(branchFilter(null), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC065 getBranchPage: dealer of the account does not exist")
    void branchPageNeedsTheOwnDealer() {
        signIn(1L, 999L, null, "ROLE_DEALER");

        assertError(() -> service.getBranchPage(branchFilter(null), PageRequest.of(0, 20)),
                ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC066 getBranchPage: dealer of the account is inactive")
    void refusesAnInactiveOwnDealer() {
        signInDealer();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertError(() -> service.getBranchPage(branchFilter(null), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC067 getBranchPage: other factory role")
    void refusesOtherFactoryRoles() {
        signIn(20L, null, null, "ROLE_CS");

        assertError(() -> service.getBranchPage(branchFilter(DEALER_ID), PageRequest.of(0, 20)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC068 getBranchPage: Sales does not choose a dealer")
    void branchPageNeedsADealerId() {
        signInSales();

        assertError(() -> service.getBranchPage(branchFilter(null), PageRequest.of(0, 20)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC069 getBranchPage: Accountant asks for an unknown dealer")
    void branchPageNeedsAnExistingDealer() {
        signInAccountant();

        assertError(() -> service.getBranchPage(branchFilter(999L), PageRequest.of(0, 20)),
                ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getBranchDetail ----------

    @Test
    @DisplayName("UTC070 getBranchDetail: branch of the own dealer")
    void showsABranch() {
        signInDealer();
        when(branchRepository.findByIdAndDealerId(BRANCH_ID, DEALER_ID)).thenReturn(Optional.of(branch));

        BranchListItemResponse response = service.getBranchDetail(BRANCH_ID);

        assertThat(response.getBranchName()).isEqualTo("Sao Mai Branch 1");
        assertThat(response.getLoginUsername()).isEqualTo("branch-7-CN-01");
    }

    @Test
    @DisplayName("UTC071 getBranchDetail: branch of another dealer")
    void refusesABranchOfAnotherDealer() {
        signInDealer();

        assertError(() -> service.getBranchDetail(10L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC072 getBranchDetail: user is not a dealer")
    void branchDetailNeedsADealerAccount() {
        signInSales();

        assertError(() -> service.getBranchDetail(BRANCH_ID), ErrorCode.FORBIDDEN);
    }

    // ---------- getBranchOrderSummary ----------

    @Test
    @DisplayName("UTC073 getBranchOrderSummary: orders of an own branch")
    void showsTheOrderSummaryOfABranch() {
        signInDealer();
        when(branchRepository.findByIdAndDealerId(BRANCH_ID, DEALER_ID)).thenReturn(Optional.of(branch));
        BranchOrderSummaryResponse summary = BranchOrderSummaryResponse.builder().totalOrders(4)
                .retailTotal(money(8_000_000)).build();
        when(rxOrderService.getBranchOrderSummary(DEALER_ID, BRANCH_ID)).thenReturn(summary);

        assertThat(service.getBranchOrderSummary(BRANCH_ID)).isSameAs(summary);
    }

    @Test
    @DisplayName("UTC074 getBranchOrderSummary: branch of another dealer")
    void refusesTheSummaryOfAnotherDealer() {
        signInDealer();

        assertError(() -> service.getBranchOrderSummary(10L), ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(rxOrderService);
    }

    // ---------- getMyDealer ----------

    @Test
    @DisplayName("UTC075 getMyDealer: head office, discount is hidden")
    void showsTheOwnDealer() {
        signInDealer();
        when(salesAssignmentRepository.findCurrentActiveSales(DEALER_ID)).thenReturn(Optional.of(sales));

        DealerResponse response = service.getMyDealer();

        assertThat(response.getName()).isEqualTo("Sao Mai Optical");
        assertThat(response.getSalesEmployeeCode()).isEqualTo("NV05");
        assertThat(response.getSalesName()).isEqualTo("Nguyen An");
        assertThat(response.getDefaultDiscountPct()).isNull();
        assertThat(response.getCreditLimit()).isEqualByComparingTo("10000000");
        assertThat(response.getPaymentTermDays()).isEqualTo(30);
    }

    @Test
    @DisplayName("UTC076 getMyDealer: branch account, credit terms are hidden too")
    void showsTheDealerToABranch() {
        signInBranch();

        DealerResponse response = service.getMyDealer();

        assertThat(response.getDefaultDiscountPct()).isNull();
        assertThat(response.getCreditLimit()).isNull();
        assertThat(response.getPaymentTermDays()).isNull();
        assertThat(response.getSalesEmployeeCode()).isNull();
    }

    @Test
    @DisplayName("UTC077 getMyDealer: staff account")
    void myDealerNeedsADealerAccount() {
        signInSales();

        assertError(() -> service.getMyDealer(), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC078 getMyDealer: dealer does not exist")
    void myDealerNeedsADealer() {
        signIn(1L, 999L, null, "ROLE_DEALER");

        assertError(() -> service.getMyDealer(), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- verifyDealerCode ----------

    @Test
    @DisplayName("UTC079 verifyDealerCode: official code replaces the provisional code")
    void verifiesTheDealerCode() {
        signInAccountant();
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        User accountant = User.builder().id(ACCOUNTANT_ID).username("accountant").build();
        when(userRepository.getReferenceById(ACCOUNTANT_ID)).thenReturn(accountant);

        DealerResponse response = service.verifyDealerCode(DEALER_ID, verifyRequest(" 1234 ", 1));

        assertThat(response.getDealerCode()).isEqualTo("1234");
        assertThat(response.getCodeStatus()).isEqualTo(DealerCodeStatus.VERIFIED);
        assertThat(response.getVerifiedBy()).isEqualTo("accountant");
        assertThat(response.getVerifiedAt()).isEqualTo(NOW);
        assertThat(dealer.getUpdatedBy()).isEqualTo(ACCOUNTANT_ID);
        verify(dealerRepository).saveAndFlush(dealer);
    }

    @Test
    @DisplayName("UTC080 verifyDealerCode: dealer does not exist")
    void verifyingNeedsADealer() {
        signInAccountant();

        assertError(() -> service.verifyDealerCode(999L, verifyRequest("1234", 1)), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC081 verifyDealerCode: dealer was rejected by the Director")
    void refusesARejectedDealer() {
        signInAccountant();
        dealer.setStatus(DealerStatus.REJECTED);

        assertNotSaved(() -> service.verifyDealerCode(DEALER_ID, verifyRequest("1234", 1)),
                ErrorCode.DEALER_REJECTED);
    }

    @Test
    @DisplayName("UTC082 verifyDealerCode: code is already verified")
    void refusesAVerifiedCode() {
        signInAccountant();
        dealer.setCodeStatus(DealerCodeStatus.VERIFIED);

        assertNotSaved(() -> service.verifyDealerCode(DEALER_ID, verifyRequest("1234", 1)),
                ErrorCode.DEALER_CODE_VERIFIED);
    }

    @Test
    @DisplayName("UTC083 verifyDealerCode: dealer was changed by another user")
    void refusesAStaleVerification() {
        signInAccountant();

        assertNotSaved(() -> service.verifyDealerCode(DEALER_ID, verifyRequest("1234", 0)), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC084 verifyDealerCode: official code of another dealer")
    void refusesAUsedDealerCode() {
        signInAccountant();
        when(dealerRepository.existsByDealerCodeIgnoreCaseAndIdNot("1234", DEALER_ID)).thenReturn(true);

        AppException error = assertNotSaved(
                () -> service.verifyDealerCode(DEALER_ID, verifyRequest("1234", 1)), ErrorCode.DUPLICATE_RESOURCE);

        assertThat(error.getArgs()).containsExactly("dealerCode", "1234");
    }

    // ---------- getDealer ----------

    @Test
    @DisplayName("UTC085 getDealer: Accountant sees the debt note, the license and the whole history")
    void showsTheDealerToTheAccountant() {
        signInAccountant();
        history();
        when(branchRepository.countByDealerId(DEALER_ID)).thenReturn(2L);
        when(salesAssignmentRepository.findCurrentActiveSales(DEALER_ID)).thenReturn(Optional.of(sales));
        when(employeeRepository.findByUserId(SALES_ID)).thenReturn(Optional.of(sales));
        when(attachmentRepository.findFirstByDealerIdOrderByUploadedAtDesc(DEALER_ID))
                .thenReturn(Optional.of(Attachment.builder().fileUrl("license.pdf").build()));

        DealerResponse response = service.getDealer(DEALER_ID);

        assertThat(response.getDebtNote()).isEqualTo("Pays late");
        assertThat(response.getBranchCount()).isEqualTo(2);
        assertThat(response.getCreatedBy()).isEqualTo("Nguyen An");
        assertThat(response.getBusinessLicenseUrl()).isEqualTo("license.pdf");
        assertThat(response.getDefaultDiscountPct()).isEqualByComparingTo("45");
        assertThat(response.getSalesAssignments())
                .extracting(DealerResponse.SalesAssignmentResponse::assignedBy).containsExactly("accountant", null);
        assertThat(response.getHistory()).extracting(DealerResponse.HistoryEntry::field)
                .containsExactly("debtNote", "salesInCharge", "creditLimit", "salesInCharge");
    }

    @Test
    @DisplayName("UTC086 getDealer: Director sees the debt note")
    void showsTheDebtNoteToTheDirector() {
        signIn(30L, null, null, "ROLE_DIRECTOR");

        assertThat(service.getDealer(DEALER_ID).getDebtNote()).isEqualTo("Pays late");
    }

    @Test
    @DisplayName("UTC087 getDealer: Sales does not see the debt note")
    void hidesTheDebtNoteFromTheSales() {
        signInSales();
        history();
        dealer.setCreatedBy(null);

        DealerResponse response = service.getDealer(DEALER_ID);

        assertThat(response.getDebtNote()).isNull();
        assertThat(response.getCreatedBy()).isNull();
        assertThat(response.getHistory()).extracting(DealerResponse.HistoryEntry::field)
                .containsExactly("salesInCharge", "creditLimit", "salesInCharge");
    }

    @Test
    @DisplayName("UTC088 getDealer: dealer account does not see the discount and the creator")
    void hidesTheDiscountFromTheDealer() {
        signInDealer();

        DealerResponse response = service.getDealer(DEALER_ID);

        assertThat(response.getDefaultDiscountPct()).isNull();
        assertThat(response.getDebtNote()).isNull();
        assertThat(response.getCreditLimit()).isEqualByComparingTo("10000000");
        verifyNoInteractions(employeeRepository);
    }

    @Test
    @DisplayName("UTC089 getDealer: dealer no longer exists")
    void dealerWasDeleted() {
        signIn(1L, 999L, null, "ROLE_DEALER");

        assertError(() -> service.getDealer(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getDealerByCode ----------

    @Test
    @DisplayName("UTC090 getDealerByCode: active assigned dealer")
    void findsADealerByCode() {
        signInSales();
        when(dealerRepository.findByDealerCodeIgnoreCase("tmp00001")).thenReturn(Optional.of(dealer));

        DealerResponse response = service.getDealerByCode(" tmp00001 ");

        assertThat(response.getDealerCode()).isEqualTo("TMP00001");
        assertThat(response.getTaxCode()).isEqualTo("0100000001");
        assertThat(response.getDefaultDiscountPct()).isEqualByComparingTo("45");
    }

    @Test
    @DisplayName("UTC091 getDealerByCode: unknown code")
    void refusesAnUnknownCode() {
        signInSales();

        assertError(() -> service.getDealerByCode("9999"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC092 getDealerByCode: dealer is inactive")
    void refusesTheCodeOfAnInactiveDealer() {
        signInSales();
        dealer.setStatus(DealerStatus.INACTIVE);
        when(dealerRepository.findByDealerCodeIgnoreCase("TMP00001")).thenReturn(Optional.of(dealer));

        assertError(() -> service.getDealerByCode("TMP00001"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC093 getDealerByCode: dealer of another Sales")
    void refusesTheCodeOfAnotherSales() {
        signIn(6L, null, null, "ROLE_SALES");
        when(dealerRepository.findByDealerCodeIgnoreCase("TMP00001")).thenReturn(Optional.of(dealer));

        assertError(() -> service.getDealerByCode("TMP00001"), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC094 getDealerByCode: no code")
    void lookupNeedsACode() {
        signInSales();

        assertError(() -> service.getDealerByCode(null), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC095 getDealerByCode: blank code")
    void lookupRefusesABlankCode() {
        signInSales();

        assertError(() -> service.getDealerByCode("  "), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC096 getDealerByCode: user is not a Sales")
    void lookupNeedsASales() {
        signInAccountant();

        assertError(() -> service.getDealerByCode("TMP00001"), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC097 getDealerByCode: Sales role on an account of a dealer")
    void lookupRefusesADealerScope() {
        signIn(SALES_ID, DEALER_ID, null, "ROLE_SALES");

        assertError(() -> service.getDealerByCode("TMP00001"), ErrorCode.FORBIDDEN);
    }

    // ---------- getCreditStatus ----------

    @Test
    @DisplayName("UTC098 getCreditStatus: staff get the breakdown")
    void showsTheCreditBreakdownToStaff() {
        signInAccountant();

        assertThat(service.getCreditStatus(DEALER_ID).dealerId()).isEqualTo(DEALER_ID);

        verify(creditCalculationService).calculate(DEALER_ID, true);
    }

    @Test
    @DisplayName("UTC099 getCreditStatus: dealer account gets no breakdown")
    void hidesTheCreditBreakdownFromTheDealer() {
        signInDealer();

        assertThat(service.getCreditStatus(DEALER_ID).dealerId()).isEqualTo(DEALER_ID);

        verify(creditCalculationService).calculate(DEALER_ID, false);
    }

    @Test
    @DisplayName("UTC100 getCreditStatus: dealer account asks for another dealer")
    void refusesTheCreditOfAnotherDealer() {
        signInDealer();

        assertError(() -> service.getCreditStatus(8L), ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(creditCalculationService);
    }

    // ---------- updateCreditTerms ----------

    @Test
    @DisplayName("UTC101 updateCreditTerms: higher limit releases held orders")
    void raisesTheLimit() {
        signInAccountant();
        limits("5000000", "50000000");
        when(creditCalculationService.releaseHeldOrders(DEALER_ID)).thenReturn(List.of(
                RxOrder.builder().orderCode("RX-1").build(), RxOrder.builder().orderCode("RX-2").build()));

        DealerResponse response = service.updateCreditTerms(DEALER_ID, terms(50_000_000, 30, null, 1));

        assertThat(response.getCreditLimit()).isEqualByComparingTo("50000000");
        assertThat(response.getReleasedOrderCodes()).containsExactly("RX-1", "RX-2");
        assertThat(response.getDebtNote()).isEqualTo("Pays late");
        assertThat(dealer.getUpdatedBy()).isEqualTo(ACCOUNTANT_ID);
        verify(dealerRepository).saveAndFlush(dealer);
    }

    @Test
    @DisplayName("UTC102 updateCreditTerms: lower limit and empty debt note")
    void lowersTheLimit() {
        signInAccountant();
        limits("5000000", "50000000");

        DealerResponse response = service.updateCreditTerms(DEALER_ID, terms(5_000_000, 30, " ", 1));

        assertThat(response.getCreditLimit()).isEqualByComparingTo("5000000");
        assertThat(response.getDebtNote()).isNull();
        assertThat(response.getReleasedOrderCodes()).isEmpty();
        verify(creditCalculationService, never()).releaseHeldOrders(anyLong());
    }

    @Test
    @DisplayName("UTC103 updateCreditTerms: only the payment term changes")
    void changesThePaymentTerm() {
        signInAccountant();

        DealerResponse response = service.updateCreditTerms(DEALER_ID, terms(10_000_000, 45, null, 1));

        assertThat(response.getPaymentTermDays()).isEqualTo(45);
        assertThat(response.getReleasedOrderCodes()).isEmpty();
    }

    @Test
    @DisplayName("UTC104 updateCreditTerms: only the debt note changes")
    void changesTheDebtNote() {
        signInAccountant();

        DealerResponse response = service.updateCreditTerms(DEALER_ID, terms(10_000_000, 30, " Pays on time ", 1));

        assertThat(response.getDebtNote()).isEqualTo("Pays on time");
    }

    @Test
    @DisplayName("UTC105 updateCreditTerms: limit below the minimum")
    void refusesALimitBelowTheMinimum() {
        signInAccountant();
        limits("5000000", "50000000");

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(4_999_999, 30, null, 1)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC106 updateCreditTerms: limit above the maximum")
    void refusesALimitAboveTheMaximum() {
        signInAccountant();
        limits("5000000", "50000000");

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(50_000_001, 30, null, 1)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC107 updateCreditTerms: unreadable parameter falls back to 1,000,000,000")
    void usesTheDefaultMaximum() {
        signInAccountant();
        limits("5000000", "abc");

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(1_000_000_001, 30, null, 1)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
    }

    @Test
    @DisplayName("UTC108 updateCreditTerms: nothing changes")
    void refusesUnchangedTerms() {
        signInAccountant();

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(10_000_000, 30, null, 1)),
                ErrorCode.NO_CHANGES);
    }

    @Test
    @DisplayName("UTC109 updateCreditTerms: dealer is not active")
    void refusesTermsOfAPendingDealer() {
        signInAccountant();
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(15_000_000, 30, null, 1)),
                ErrorCode.DEALER_STATUS_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC110 updateCreditTerms: dealer was changed by another user")
    void refusesStaleTerms() {
        signInAccountant();

        assertNotSaved(() -> service.updateCreditTerms(DEALER_ID, terms(15_000_000, 30, null, 0)),
                ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC111 updateCreditTerms: dealer does not exist")
    void termsNeedADealer() {
        signInAccountant();

        assertNotSaved(() -> service.updateCreditTerms(999L, terms(15_000_000, 30, null, 1)),
                ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- reassignSales ----------

    @Test
    @DisplayName("UTC112 reassignSales: another Sales takes over the dealer")
    void reassignsTheSales() {
        signInAccountant();
        SalesAssignment current = currentAssignment();
        Employee next = nextSales();
        User accountant = User.builder().id(ACCOUNTANT_ID).username("accountant").build();
        when(userRepository.getReferenceById(ACCOUNTANT_ID)).thenReturn(accountant);

        service.reassignSales(DEALER_ID, reassign(51L, 3L, 1));

        List<SalesAssignment> saved = savedAssignments();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0)).isSameAs(current);
        assertThat(saved.get(1).getSalesEmployee()).isSameAs(next);
        assertThat(saved.get(1).getStartAt()).isNotNull().isEqualTo(current.getEndAt());
        assertThat(saved.get(1).getEndAt()).isNull();
        assertThat(saved.get(1).getReason()).isEqualTo("Region change");
        assertThat(saved.get(1).getAssignedBy()).isSameAs(accountant);
        assertThat(dealer.getUpdatedBy()).isEqualTo(ACCOUNTANT_ID);
    }

    @Test
    @DisplayName("UTC113 reassignSales: pending dealer without a Sales")
    void assignsTheFirstSales() {
        signInAccountant();
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        Employee next = nextSales();

        service.reassignSales(DEALER_ID, reassign(51L, null, 1));

        assertThat(savedAssignments()).extracting(SalesAssignment::getSalesEmployee).containsExactly(next);
    }

    @Test
    @DisplayName("UTC114 reassignSales: dealer does not exist")
    void reassigningNeedsADealer() {
        signInAccountant();

        assertNotReassigned(999L, reassign(51L, 3L, 1), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC115 reassignSales: dealer is inactive")
    void refusesToReassignAnInactiveDealer() {
        signInAccountant();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertNotReassigned(DEALER_ID, reassign(51L, 3L, 1), ErrorCode.DEALER_STATUS_NOT_ALLOWED);
    }

    @Test
    @DisplayName("UTC116 reassignSales: dealer was changed by another user")
    void refusesAStaleReassignment() {
        signInAccountant();

        assertNotReassigned(DEALER_ID, reassign(51L, 3L, 0), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC117 reassignSales: Sales in charge was changed meanwhile")
    void refusesAnOutdatedAssignment() {
        signInAccountant();
        currentAssignment();

        assertNotReassigned(DEALER_ID, reassign(51L, 2L, 1), ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC118 reassignSales: selected employee is not an active Sales")
    void refusesAnInvalidSales() {
        signInAccountant();
        currentAssignment();

        assertNotReassigned(DEALER_ID, reassign(51L, 3L, 1), ErrorCode.INVALID_SALES_EMPLOYEE);
    }

    @Test
    @DisplayName("UTC119 reassignSales: same Sales is selected")
    void refusesTheSameSales() {
        signInAccountant();
        currentAssignment();
        when(employeeRepository.isActiveSales(50L)).thenReturn(true);

        assertNotReassigned(DEALER_ID, reassign(50L, 3L, 1), ErrorCode.NO_CHANGES);
    }

    @Test
    @DisplayName("UTC120 reassignSales: selected employee no longer exists")
    void reassigningNeedsAnEmployee() {
        signInAccountant();
        when(employeeRepository.isActiveSales(51L)).thenReturn(true);

        assertNotReassigned(DEALER_ID, reassign(51L, null, 1), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- data ----------

    private void signIn(Long userId, Long dealerId, Long branchId, String... authorityNames) {
        var authorities = Stream.of(authorityNames).map(SimpleGrantedAuthority::new).toList();
        var principal = UserPrincipal.builder().id(userId).username("user").dealerId(dealerId).branchId(branchId)
                .authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void signInSales() {
        signIn(SALES_ID, null, null, "ROLE_SALES");
    }

    private void signInAccountant() {
        signIn(ACCOUNTANT_ID, null, null, "ROLE_ACCOUNTANT", "DEALER_FINANCE_MANAGE");
    }

    private void signInDealer() {
        signIn(1L, DEALER_ID, null, "ROLE_DEALER");
    }

    private void signInBranch() {
        signIn(2L, DEALER_ID, BRANCH_ID, "ROLE_BRANCH");
    }

    /** Dealers b002 and A001: A001 is the lower one in every sortable column. */
    private void listed() {
        Dealer second = Dealer.builder().id(12L).dealerCode("b002").name("beta Optical").status(DealerStatus.INACTIVE)
                .creditLimit(money(100_000_000)).createdAt(NOW).build();
        Dealer first = Dealer.builder().id(11L).dealerCode("A001").name("Alpha Optical").status(DealerStatus.ACTIVE)
                .creditLimit(money(10_000_000)).createdAt(NOW.minusDays(1)).debtNote("Pays late").build();
        lenient().when(dealerRepository.findAll(any(Specification.class))).thenReturn(List.of(second, first));
        lenient().when(creditCalculationService.calculateSummaries(anyCollection())).thenReturn(Map.of(
                11L, CreditStatusResponse.builder().currentDebt(money(1_000_000)).openOrders(BigDecimal.ZERO)
                        .creditUsed(money(1_000_000)).availableCredit(money(9_000_000))
                        .overdueAmount(BigDecimal.ZERO).status(CreditStatus.NORMAL).build(),
                12L, CreditStatusResponse.builder().currentDebt(money(78_000_000)).openOrders(money(12_000_000))
                        .creditUsed(money(90_000_000)).availableCredit(money(10_000_000)).overdueCount(1)
                        .overdueAmount(money(2_000_000)).dueSoonCount(1).status(CreditStatus.NEAR_LIMIT).build()));
        var count = Mockito.mock(BranchRepository.DealerBranchCount.class);
        lenient().when(count.getDealerId()).thenReturn(11L);
        lenient().when(count.getBranchCount()).thenReturn(3L);
        lenient().when(branchRepository.countBranchesByDealerIds(anyCollection())).thenReturn(List.of(count));
        lenient().when(salesAssignmentRepository.findCurrentActiveSalesByDealerIds(anyCollection())).thenReturn(
                List.of(SalesAssignment.builder().dealer(first).salesEmployee(sales).build()));
    }

    private void newDealerAccount(boolean pending) {
        when(codeGeneratorService.generateTemporaryDealerCode()).thenReturn("TMP00002");
        when(userAccountService.findActiveEmployeeByUserId(SALES_ID)).thenReturn(Optional.of(sales));
        when(userAccountService.createDealerHeadOfficeAccount(eq("TMP00002"), eq("new@ipoms.vn"), eq("0900000002"),
                anyString(), eq(pending), eq(SALES_ID))).thenReturn(headOffice);
    }

    private void branchesFound() {
        when(branchRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(branch)));
    }

    private Sort usedSort() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(branchRepository).findAll(any(Specification.class), pageable.capture());
        return pageable.getValue().getSort();
    }

    private void history() {
        User accountant = User.builder().username("accountant").build();
        when(salesAssignmentRepository.findHistoryByDealerId(DEALER_ID)).thenReturn(List.of(
                SalesAssignment.builder().id(3L).salesEmployee(sales).startAt(NOW.minusDays(2))
                        .assignedBy(accountant).build(),
                SalesAssignment.builder().id(2L).salesEmployee(sales).startAt(NOW.minusDays(9))
                        .endAt(NOW.minusDays(2)).build()));
        when(dealerAuditHistoryReader.read(DEALER_ID)).thenReturn(List.of(
                new DealerResponse.HistoryEntry(NOW.minusDays(1), "accountant", "CREDIT_TERMS", "debtNote",
                        null, "Pays late", null),
                new DealerResponse.HistoryEntry(NOW.minusDays(5), "accountant", "CREDIT_TERMS", "creditLimit",
                        "5000000", "10000000", null)));
    }

    private void limits(String min, String max) {
        when(systemParameterRepository.findByParamKey("MIN_CREDIT_LIMIT"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue(min).build()));
        when(systemParameterRepository.findByParamKey("MAX_CREDIT_LIMIT"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue(max).build()));
    }

    private SalesAssignment currentAssignment() {
        SalesAssignment current = SalesAssignment.builder().id(3L).dealer(dealer).salesEmployee(sales)
                .startAt(NOW.minusDays(9)).build();
        when(salesAssignmentRepository.findFirstByDealerIdAndEndAtIsNull(DEALER_ID)).thenReturn(Optional.of(current));
        return current;
    }

    private Employee nextSales() {
        Employee next = Employee.builder().id(51L).employeeCode("NV06").fullName("Tran Binh").build();
        when(employeeRepository.isActiveSales(51L)).thenReturn(true);
        when(employeeRepository.findById(51L)).thenReturn(Optional.of(next));
        return next;
    }

    private Dealer savedDealer() {
        ArgumentCaptor<Dealer> saved = ArgumentCaptor.forClass(Dealer.class);
        verify(dealerRepository).save(saved.capture());
        return saved.getValue();
    }

    private List<SalesAssignment> savedAssignments() {
        ArgumentCaptor<SalesAssignment> saved = ArgumentCaptor.forClass(SalesAssignment.class);
        verify(salesAssignmentRepository, Mockito.atLeastOnce()).save(saved.capture());
        return saved.getAllValues();
    }

    /** The private result records carry a temporary password, so their text must not contain it. */
    private static String resultText(String recordName, Class<?> firstField) throws Exception {
        for (Class<?> type : DealerServiceImpl.class.getDeclaredClasses()) {
            if (type.getSimpleName().equals(recordName)) {
                var constructor = type.getDeclaredConstructor(firstField, String.class);
                constructor.setAccessible(true);
                return constructor.newInstance(null, "secret").toString();
            }
        }
        throw new IllegalStateException(recordName);
    }

    private static CreateDealerRequest dealerRequest(String discount, String reason) {
        CreateDealerRequest request = new CreateDealerRequest();
        request.setDealerName(" New Optical ");
        request.setTaxCode("0200000002");
        request.setAddress("10 Tran Phu");
        request.setContactPerson("Le Chi");
        request.setPhone("0900000002");
        request.setEmail("New@ipoms.vn");
        request.setDiscountPercent(new BigDecimal(discount));
        request.setOverMaxReason(reason);
        return request;
    }

    private static CreateBranchRequest branchRequest(Long dealerId) {
        CreateBranchRequest request = new CreateBranchRequest();
        request.setDealerId(dealerId);
        request.setBranchName(" Sao Mai Branch 2 ");
        request.setDeliveryAddress("2 Le Loi");
        request.setReceiverName("Le Chi");
        request.setPhone("0900000003");
        request.setEmail("Branch@ipoms.vn");
        return request;
    }

    private static BranchFilter branchFilter(Long dealerId) {
        BranchFilter filter = new BranchFilter();
        filter.setDealerId(dealerId);
        return filter;
    }

    private static VerifyDealerCodeRequest verifyRequest(String code, int version) {
        VerifyDealerCodeRequest request = new VerifyDealerCodeRequest();
        request.setOfficialCode(code);
        request.setVersion(version);
        return request;
    }

    private static UpdateCreditTermsRequest terms(long limit, int days, String debtNote, int version) {
        UpdateCreditTermsRequest request = new UpdateCreditTermsRequest();
        request.setCreditLimit(money(limit));
        request.setPaymentTermDays(days);
        request.setDebtNote(debtNote);
        request.setReason("Yearly review");
        request.setVersion(version);
        return request;
    }

    private static ReassignSalesRequest reassign(Long employeeId, Long assignmentId, int version) {
        ReassignSalesRequest request = new ReassignSalesRequest();
        request.setSalesEmployeeId(employeeId);
        request.setCurrentAssignmentId(assignmentId);
        request.setReason(" Region change ");
        request.setVersion(version);
        return request;
    }

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }

    private static List<String> codes(PageResponse<DealerResponse> page) {
        return page.content().stream().map(DealerResponse::getDealerCode)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private AppException assertNotSaved(ThrowingCallable call, ErrorCode code) {
        AppException error = assertError(call, code);
        verify(dealerRepository, never()).saveAndFlush(any());
        return error;
    }

    private void assertNotReassigned(Long dealerId, ReassignSalesRequest request, ErrorCode code) {
        assertNotSaved(() -> service.reassignSales(dealerId, request), code);
    }

    private static AppException assertError(ThrowingCallable call, ErrorCode code) {
        AppException[] error = new AppException[1];
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, thrown -> error[0] = thrown);
        assertThat(error[0].getErrorCode()).isEqualTo(code);
        return error[0];
    }
}
