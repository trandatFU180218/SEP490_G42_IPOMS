package vn.ipoms.service.approval;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.dto.request.approval.ApprovalRequestFilter;
import vn.ipoms.dto.request.approval.CreateDealerDiscountRequest;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.request.approval.ReviewApprovalRequest;
import vn.ipoms.dto.response.approval.ApprovalRequestPageResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyPriceType;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.ApprovalRequestSpecification;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.approval.impl.ApprovalRequestServiceImpl;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.util.DateTimeUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of ApprovalRequestServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class ApprovalRequestServiceImplTest {

    private static final Long REQUEST_ID = 70L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 9, 0);
    private static final String SALES_EMAIL = "sales01@ipoms.vn";
    private static final String ACCOUNTANT_EMAIL = "accountant@ipoms.vn";

    @Mock private ApprovalRequestRepository repository;
    @Mock private CreditRequestRepository creditRequestRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private UserRepository userRepository;
    @Mock private StaleRequestCloser staleRequestCloser;
    @Mock private EmailService emailService;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private SystemParameterService systemParameterService;

    @InjectMocks private ApprovalRequestServiceImpl service;

    private User sales;
    private User director;
    private User accountant;
    private User dealerUser;
    private Dealer dealer;
    private RxOrder order;
    private WarrantyRequest warranty;

    @BeforeEach
    void setUp() {
        sales = User.builder().id(5L).username("sales01").email(SALES_EMAIL).build();
        director = User.builder().id(30L).username("director").build();
        accountant = User.builder().id(40L).username("accountant").email(ACCOUNTANT_EMAIL).build();
        dealerUser = User.builder().id(1L).username("dealer").passwordHash("old-hash")
                .status(UserAccountStatus.LOCKED).build();
        dealer = Dealer.builder().id(7L).dealerCode("SM").name("Sao Mai Optical").status(DealerStatus.ACTIVE)
                .headOfficeUser(dealerUser).defaultDiscountPct(new BigDecimal("45")).build();
        order = RxOrder.builder().id(100L).orderCode("RX-100").dealer(dealer)
                .orderStatus(OrderStatus.builder().id(OrderStatusCode.PENDING.getId()).build())
                .holdDiscount(true).holdReason("Discount above the maximum").build();
        warranty = WarrantyRequest.builder().id(20L).requestCode("WR-20").eye(WarrantyEye.R)
                .orderItem(OrderItem.builder().rxOrder(order).build())
                .processingStatus(WarrantyProcessingStatus.CHARGEABLE).build();

        signIn(director, "APPROVAL_REQUEST_REVIEW");
        lenient().when(userRepository.getReferenceById(30L)).thenReturn(director);
        lenient().when(userRepository.findActiveRecipientsByRoleCode("ACCOUNTANT"))
                .thenReturn(List.of(accountant));
        lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        givenOtherRequestsOfDealer(List.of());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---- approve ----

    @Test
    @DisplayName("UTC001 approve: order discount")
    void approveOrderDiscountRemovesHold() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        ApprovalRequestResponse response = approve("OK");

        assertDecided(response, ApprovalStatus.APPROVED, "OK");
        assertThat(order.isHoldDiscount()).isFalse();
        verify(rxOrderRepository).save(order);
        assertEmailsSent("IPOMS approval AP-70 - APPROVED",
                "Approval request AP-70 (ORDER_DISCOUNT) was APPROVED. Decision note: OK");
    }

    @Test
    @DisplayName("UTC002 approve: order also on hold for credit")
    void approveOrderDiscountKeepsCreditHold() {
        order.setHoldCredit(true);
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        ApprovalRequestResponse response = approve("OK");

        assertDecided(response, ApprovalStatus.APPROVED, "OK");
        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(order.isHoldCredit()).isTrue();
    }

    @Test
    @DisplayName("UTC003 approve: order no longer on hold for discount")
    void approveRejectsOrderWithoutHold() {
        order.setHoldDiscount(false);
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC004 approve: order was returned")
    void approveRejectsReturnedOrder() {
        order.setOrderStatus(OrderStatus.builder().id(OrderStatusCode.RETURNED.getId()).build());
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertTargetChanged(() -> approve("OK"));

        assertThat(order.isHoldDiscount()).isTrue();
    }

    @Test
    @DisplayName("UTC005 approve: outdated version")
    void approveRejectsStaleVersion() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT).setVersion(2);

        assertError(() -> approve("OK"), ErrorCode.STALE_DATA);

        assertNothingDecided();
    }

    @Test
    @DisplayName("UTC006 approve: request already decided")
    void approveRejectsDecidedRequest() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT).setStatus(ApprovalStatus.APPROVED);

        assertError(() -> approve("OK"), ErrorCode.APPROVAL_REQUEST_STATE_CHANGED);

        assertNothingDecided();
        verifyNoInteractions(staleRequestCloser);
    }

    @Test
    @DisplayName("UTC007 approve: dealer discount")
    void approveDealerDiscountChangesDefault() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT).setCurrentDiscountPct(new BigDecimal("45"));

        ApprovalRequestResponse response = approve("OK");

        assertDecided(response, ApprovalStatus.APPROVED, "OK");
        assertThat(response.currentDiscountPct()).isEqualByComparingTo("45");
        assertThat(dealer.getDefaultDiscountPct()).isEqualByComparingTo("68");
        assertThat(dealer.getUpdatedBy()).isEqualTo(30L);
        verify(dealerRepository).save(dealer);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("UTC008 approve: dealer discount of a dealer that is not active")
    void approveDealerDiscountRejectsInactiveDealer() {
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);

        assertTargetChanged(() -> approve("OK"));

        assertThat(dealer.getDefaultDiscountPct()).isEqualByComparingTo("45");
    }

    @Test
    @DisplayName("UTC009 approve: new dealer")
    void approveNewDealerActivatesAccounts() {
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        dealerUser.setFailedLoginCount(3);
        dealerUser.setLockedUntil(LocalDateTime.of(2026, 12, 31, 0, 0));
        User branchUser = User.builder().id(2L).status(UserAccountStatus.LOCKED).build();
        givenBranch(branchUser);
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS);
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");

        ApprovalRequestResponse response;
        try (MockedStatic<DateTimeUtils> clock =
                Mockito.mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS)) {
            clock.when(DateTimeUtils::now).thenReturn(NOW);
            response = approve("OK");
        }

        assertDecided(response, ApprovalStatus.APPROVED, "OK");
        assertThat(dealer.getStatus()).isEqualTo(DealerStatus.ACTIVE);
        assertThat(dealer.getUpdatedBy()).isEqualTo(30L);
        for (User account : List.of(dealerUser, branchUser)) {
            assertThat(account.getStatus()).isEqualTo(UserAccountStatus.ACTIVE);
            assertThat(account.getPasswordHash()).isEqualTo("new-hash");
            assertThat(account.isMustChangePassword()).isTrue();
            assertThat(account.getFailedLoginCount()).isZero();
            assertThat(account.getLockedUntil()).isNull();
            assertThat(account.getAuthValidAfter()).isEqualTo(NOW.plusSeconds(1));
            verify(userRepository).save(account);
        }
        assertEmailsSent("IPOMS approval AP-70 - APPROVED",
                "Approval request AP-70 (NEW_DEALER_TERMS) was APPROVED. Decision note: OK");
    }

    @Test
    @DisplayName("UTC010 approve: new dealer that is already active")
    void approveNewDealerRejectsActiveDealer() {
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC011 approve: warranty price")
    void approveWarrantyPriceSetsPreferentialPrice() {
        givenRequest(ApprovalRequestType.WARRANTY_PRICE).setRequestedValue(new BigDecimal("150000"));

        ApprovalRequestResponse response = approve("OK");

        assertDecided(response, ApprovalStatus.APPROVED, "OK");
        assertThat(warranty.getPriceType()).isEqualTo(WarrantyPriceType.PREFERENTIAL);
        assertThat(warranty.getPricePerEye()).isEqualByComparingTo("150000");
        verify(warrantyRequestRepository).save(warranty);
    }

    @Test
    @DisplayName("UTC012 approve: warranty request is closed")
    void approveWarrantyPriceRejectsClosedWarranty() {
        warranty.setProcessingStatus(WarrantyProcessingStatus.CLOSED);
        givenRequest(ApprovalRequestType.WARRANTY_PRICE);

        assertTargetChanged(() -> approve("OK"));

        assertThat(warranty.getPriceType()).isNull();
    }

    @Test
    @DisplayName("UTC013 approve: warranty remake is in production")
    void approveWarrantyPriceRejectsWarrantyInProduction() {
        warranty.setProcessingStatus(WarrantyProcessingStatus.IN_PRODUCTION);
        givenRequest(ApprovalRequestType.WARRANTY_PRICE);

        assertTargetChanged(() -> approve("OK"));

        assertThat(warranty.getPriceType()).isNull();
    }

    @Test
    @DisplayName("UTC014 approve: new dealer request without a dealer")
    void approveNewDealerRejectsMissingDealer() {
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS).setDealer(null);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC015 approve: dealer discount request without a dealer")
    void approveDealerDiscountRejectsMissingDealer() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT).setDealer(null);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC016 approve: order discount request without an order")
    void approveOrderDiscountRejectsMissingOrder() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT).setRxOrder(null);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC017 approve: warranty price request without a warranty request")
    void approveWarrantyPriceRejectsMissingWarranty() {
        givenRequest(ApprovalRequestType.WARRANTY_PRICE).setWarrantyRequest(null);

        assertTargetChanged(() -> approve("OK"));
    }

    @Test
    @DisplayName("UTC018 approve: request does not exist")
    void approveRejectsUnknownRequest() {
        assertError(() -> approve("OK"), ErrorCode.RESOURCE_NOT_FOUND);

        assertNothingDecided();
    }

    @Test
    @DisplayName("UTC019 approve: not signed in")
    void approveRequiresSignIn() {
        SecurityContextHolder.clearContext();
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertError(() -> approve("OK"), ErrorCode.UNAUTHORIZED);

        assertNothingDecided();
    }

    @Test
    @DisplayName("UTC020 approve: empty note")
    void approveWithEmptyNoteSendsNoNote() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertDecided(approve(""), ApprovalStatus.APPROVED, "");

        assertEmailsSent("IPOMS approval AP-70 - APPROVED",
                "Approval request AP-70 (ORDER_DISCOUNT) was APPROVED.");
    }

    @Test
    @DisplayName("UTC021 approve: no note")
    void approveWithoutNoteSendsNoNote() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertDecided(approve(null), ApprovalStatus.APPROVED, null);

        assertEmailsSent("IPOMS approval AP-70 - APPROVED",
                "Approval request AP-70 (ORDER_DISCOUNT) was APPROVED.");
    }

    @Test
    @DisplayName("UTC022 approve: nobody has an email address")
    void approveWithoutRecipientsSendsNoEmail() {
        sales.setEmail("");
        accountant.setEmail(null);
        User secondAccountant = User.builder().id(41L).email(" ").build();
        when(userRepository.findActiveRecipientsByRoleCode("ACCOUNTANT"))
                .thenReturn(List.of(accountant, secondAccountant));
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertDecided(approve("OK"), ApprovalStatus.APPROVED, "OK");

        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("UTC023 approve: emails wait for the commit of the transaction")
    void approveSendsEmailsAfterCommit() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertDecided(approve("OK"), ApprovalStatus.APPROVED, "OK");
            verifyNoInteractions(emailService);

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertEmailsSent("IPOMS approval AP-70 - APPROVED",
                "Approval request AP-70 (ORDER_DISCOUNT) was APPROVED. Decision note: OK");
    }

    // ---- reject ----

    @Test
    @DisplayName("UTC024 reject: order discount with a pending credit request")
    void rejectOrderDiscountReturnsOrderAndClosesCredit() {
        order.setHoldCredit(true);
        CreditRequest credit = CreditRequest.builder().id(80L).status(ApprovalStatus.PENDING).build();
        when(creditRequestRepository.findFirstByRxOrderIdAndStatus(100L, ApprovalStatus.PENDING))
                .thenReturn(Optional.of(credit));
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        ApprovalRequestResponse response = reject("Discount too high");

        assertDecided(response, ApprovalStatus.REJECTED, "Discount too high");
        assertOrderReturned("Discount too high");
        assertThat(credit.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertThat(credit.getDecisionNote())
                .isEqualTo("The order discount request was rejected and the order was returned.");
        assertEmailsSent("IPOMS approval AP-70 - REJECTED",
                "Approval request AP-70 (ORDER_DISCOUNT) was REJECTED. Decision note: Discount too high");
    }

    @Test
    @DisplayName("UTC025 reject: order discount without a credit request")
    void rejectOrderDiscountReturnsOrder() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertDecided(reject("Discount too high"), ApprovalStatus.REJECTED, "Discount too high");

        assertOrderReturned("Discount too high");
    }

    @Test
    @DisplayName("UTC026 reject: order no longer on hold for discount")
    void rejectRejectsOrderWithoutHold() {
        order.setHoldDiscount(false);
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        assertTargetChanged(() -> reject("Discount too high"));

        verifyNoInteractions(orderStateMachineService);
    }

    @Test
    @DisplayName("UTC027 reject: dealer discount")
    void rejectDealerDiscountKeepsDefault() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);

        assertDecided(reject("Sales target not met"), ApprovalStatus.REJECTED, "Sales target not met");

        assertThat(dealer.getDefaultDiscountPct()).isEqualByComparingTo("45");
    }

    @Test
    @DisplayName("UTC028 reject: new dealer")
    void rejectNewDealerLocksAccounts() {
        dealer.setStatus(DealerStatus.PENDING_APPROVAL);
        dealerUser.setStatus(UserAccountStatus.ACTIVE);
        User branchUser = User.builder().id(2L).status(UserAccountStatus.ACTIVE).build();
        givenBranch(branchUser);
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS);

        assertDecided(reject("Missing license"), ApprovalStatus.REJECTED, "Missing license");

        assertThat(dealer.getStatus()).isEqualTo(DealerStatus.REJECTED);
        assertThat(dealer.getUpdatedBy()).isEqualTo(30L);
        assertThat(dealerUser.getStatus()).isEqualTo(UserAccountStatus.LOCKED);
        assertThat(branchUser.getStatus()).isEqualTo(UserAccountStatus.LOCKED);
        verify(userRepository).save(dealerUser);
        verify(userRepository).save(branchUser);
        verify(dealerRepository).save(dealer);
    }

    @Test
    @DisplayName("UTC029 reject: new dealer that is already active")
    void rejectNewDealerRejectsActiveDealer() {
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS);

        assertTargetChanged(() -> reject("Missing license"));

        assertThat(dealer.getStatus()).isEqualTo(DealerStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTC030 reject: dealer discount of an inactive dealer")
    void rejectDealerDiscountRejectsInactiveDealer() {
        dealer.setStatus(DealerStatus.INACTIVE);
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);

        assertTargetChanged(() -> reject("Sales target not met"));
    }

    @Test
    @DisplayName("UTC031 reject: warranty price")
    void rejectWarrantyPriceKeepsPrice() {
        givenRequest(ApprovalRequestType.WARRANTY_PRICE);

        assertDecided(reject("Standard price applies"), ApprovalStatus.REJECTED, "Standard price applies");

        assertThat(warranty.getPriceType()).isNull();
        assertThat(warranty.getPricePerEye()).isNull();
    }

    @Test
    @DisplayName("UTC032 reject: new dealer request without a dealer")
    void rejectNewDealerRejectsMissingDealer() {
        givenRequest(ApprovalRequestType.NEW_DEALER_TERMS).setDealer(null);

        assertTargetChanged(() -> reject("Missing license"));
    }

    @Test
    @DisplayName("UTC033 reject: dealer discount request without a dealer")
    void rejectDealerDiscountRejectsMissingDealer() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT).setDealer(null);

        assertTargetChanged(() -> reject("Sales target not met"));
    }

    @Test
    @DisplayName("UTC034 reject: order discount request without an order")
    void rejectOrderDiscountRejectsMissingOrder() {
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT).setRxOrder(null);

        assertTargetChanged(() -> reject("Discount too high"));
    }

    // ---- requestNewDealerTerms ----

    @Test
    @DisplayName("UTC035 requestNewDealerTerms: request is saved as pending")
    void requestNewDealerTermsSavesPendingRequest() {
        when(codeGeneratorService.nextCode(CodeType.AP)).thenReturn("AP-71");

        service.requestNewDealerTerms(
                dealer, new BigDecimal("68"), new BigDecimal("65"), "Large chain", sales);

        ArgumentCaptor<ApprovalRequest> saved = ArgumentCaptor.forClass(ApprovalRequest.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getRequestType()).isEqualTo(ApprovalRequestType.NEW_DEALER_TERMS);
        assertPendingRequest(saved.getValue(), "Large chain");
    }

    // ---- getRequests ----

    @Test
    @DisplayName("UTC036 getRequests: one page and the pending counts by type")
    void getRequestsReturnsPageAndPendingCounts() {
        ApprovalRequestFilter filter = new ApprovalRequestFilter();
        filter.setDealerId(7L);
        filter.setStatus(ApprovalStatus.APPROVED);
        filter.setType(ApprovalRequestType.DEALER_DISCOUNT);
        filter.setSalesEmployeeId(8L);
        filter.setFromDate(LocalDate.of(2026, 12, 1));
        filter.setToDate(LocalDate.of(2026, 12, 31));
        filter.setKeyword("SM");
        Pageable pageable = PageRequest.of(0, 20);
        ApprovalRequest listed = request(ApprovalRequestType.DEALER_DISCOUNT);
        listed.setStatus(ApprovalStatus.APPROVED);
        when(repository.findAll(anySpecification(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(listed), pageable, 1));
        when(repository.findAll(anySpecification())).thenReturn(List.of(
                request(ApprovalRequestType.DEALER_DISCOUNT), request(ApprovalRequestType.DEALER_DISCOUNT),
                request(ApprovalRequestType.ORDER_DISCOUNT)));
        List<ApprovalRequestFilter> usedFilters = new ArrayList<>();

        ApprovalRequestPageResponse response;
        try (MockedStatic<ApprovalRequestSpecification> specification =
                Mockito.mockStatic(ApprovalRequestSpecification.class)) {
            specification.when(() -> ApprovalRequestSpecification.from(any())).thenAnswer(call -> {
                usedFilters.add(call.getArgument(0));
                return Specification.<ApprovalRequest>where(null);
            });
            response = service.getRequests(filter, pageable);
        }

        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(REQUEST_ID);
            assertThat(row.target().dealerCode()).isEqualTo("SM");
            assertThat(row.dealerDetail()).isNull();
            assertThat(row.recentDecisions()).isEmpty();
        });
        assertPendingCounts(response, 0, 2, 1, 0);
        assertThat(usedFilters.get(0)).isSameAs(filter);
        ApprovalRequestFilter pendingFilter = usedFilters.get(1);
        assertThat(pendingFilter.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(pendingFilter.getType()).isNull();
        assertThat(pendingFilter).usingRecursiveComparison().ignoringFields("status", "type").isEqualTo(filter);
    }

    @Test
    @DisplayName("UTC037 getRequests: no request matches")
    void getRequestsReturnsEmptyPage() {
        ApprovalRequestPageResponse response =
                service.getRequests(new ApprovalRequestFilter(), PageRequest.of(0, 20));

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertPendingCounts(response, 0, 0, 0, 0);
    }

    // ---- createDealerDiscountRequest ----

    @Test
    @DisplayName("UTC038 createDealerDiscountRequest: request is saved as pending")
    void createDiscountRequestSavesPendingRequest() {
        givenSalesOfDealer(true);
        when(codeGeneratorService.nextCode(CodeType.AP)).thenReturn("AP-71");
        when(systemParameterService.getRequiredDecimal("MAX_DISCOUNT_PERCENT")).thenReturn(new BigDecimal("65"));
        when(userRepository.getReferenceById(5L)).thenReturn(sales);

        ApprovalRequestResponse response = createDiscountRequest("68", "  Large orders  ");

        assertThat(response.status()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(response.requestCode()).isEqualTo("AP-71");
        ArgumentCaptor<ApprovalRequest> saved = ArgumentCaptor.forClass(ApprovalRequest.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getRequestType()).isEqualTo(ApprovalRequestType.DEALER_DISCOUNT);
        assertThat(saved.getValue().getCurrentDiscountPct()).isEqualByComparingTo("45");
        assertPendingRequest(saved.getValue(), "Large orders");
        assertThat(dealer.getDefaultDiscountPct()).isEqualByComparingTo("45");
    }

    @Test
    @DisplayName("UTC039 createDealerDiscountRequest: dealer does not exist")
    void createDiscountRequestRejectsUnknownDealer() {
        signIn(sales, "ROLE_SALES");

        assertError(() -> createDiscountRequest("68", "Large orders"), ErrorCode.RESOURCE_NOT_FOUND);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC040 createDealerDiscountRequest: dealer of another Sales")
    void createDiscountRequestRejectsUnassignedSales() {
        givenSalesOfDealer(false);

        assertError(() -> createDiscountRequest("68", "Large orders"), ErrorCode.RESOURCE_NOT_FOUND);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC041 createDealerDiscountRequest: inactive dealer")
    void createDiscountRequestRejectsInactiveDealer() {
        givenSalesOfDealer(true);
        dealer.setStatus(DealerStatus.INACTIVE);

        assertError(() -> createDiscountRequest("68", "Large orders"), ErrorCode.DEALER_NOT_ACTIVE);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC042 createDealerDiscountRequest: discount equals the current one")
    void createDiscountRequestRejectsSameDiscount() {
        givenSalesOfDealer(true);

        assertError(() -> createDiscountRequest("45.00", "Large orders"), ErrorCode.BAD_REQUEST);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC043 createDealerDiscountRequest: another request is pending")
    void createDiscountRequestRejectsSecondPendingRequest() {
        givenSalesOfDealer(true);
        when(repository.existsByDealerIdAndRequestTypeAndStatus(
                7L, ApprovalRequestType.DEALER_DISCOUNT, ApprovalStatus.PENDING)).thenReturn(true);

        assertError(() -> createDiscountRequest("68", "Large orders"), ErrorCode.DISCOUNT_REQUEST_PENDING);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC044 createDealerDiscountRequest: not signed in")
    void createDiscountRequestRequiresSignIn() {
        SecurityContextHolder.clearContext();

        assertError(() -> createDiscountRequest("68", "Large orders"), ErrorCode.UNAUTHORIZED);

        verify(repository, never()).saveAndFlush(any());
    }

    // ---- getRequest ----

    @Test
    @DisplayName("UTC045 getRequest: Director views a new dealer request")
    void getRequestShowsDealerToDirector() {
        givenBranch(dealerUser);
        when(attachmentRepository.findFirstByDealerIdOrderByUploadedAtDesc(7L))
                .thenReturn(Optional.of(Attachment.builder().fileUrl("license.pdf").build()));
        ApprovalRequest viewed = givenRequest(ApprovalRequestType.NEW_DEALER_TERMS);
        ApprovalRequest decided = request(ApprovalRequestType.DEALER_DISCOUNT);
        decided.setId(60L);
        decided.setDecidedBy(director);
        givenOtherRequestsOfDealer(List.of(viewed, decided));

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.requestedBy().username()).isEqualTo("sales01");
        assertThat(response.decidedBy()).isNull();
        assertThat(response.dealerDetail().code()).isEqualTo("SM");
        assertThat(response.dealerDetail().branches()).extracting(ApprovalRequestResponse.BranchRef::code)
                .containsExactly("BR-01");
        assertThat(response.dealerDetail().businessLicenseUrl()).isEqualTo("license.pdf");
        assertThat(response.orderDetail()).isNull();
        assertThat(response.warrantyDetail()).isNull();
        assertThat(response.recentDecisions()).singleElement().satisfies(recent -> {
            assertThat(recent.id()).isEqualTo(60L);
            assertThat(recent.decidedBy()).isEqualTo("director");
        });
    }

    @Test
    @DisplayName("UTC046 getRequest: Sales views an order discount request of an assigned dealer")
    void getRequestShowsOrderToAssignedSales() {
        givenSalesAssignment(true);
        order.setBranch(Branch.builder().id(9L).name("Branch A").build());
        order.getItems().add(OrderItem.builder().id(101L).quantity(2)
                .lensProduct(LensProduct.builder().daisyCode("D-01").nameDaisy("Daisy 1.56").build())
                .unitPrice(new BigDecimal("500000")).lineTotal(new BigDecimal("1000000")).build());
        givenRequest(ApprovalRequestType.ORDER_DISCOUNT);

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.target().dealerId()).isEqualTo(7L);
        assertThat(response.target().orderCode()).isEqualTo("RX-100");
        assertThat(response.orderDetail().branchName()).isEqualTo("Branch A");
        assertThat(response.orderDetail().products()).containsExactly(new ApprovalRequestResponse.ProductLine(
                101L, "D-01", "Daisy 1.56", 2, new BigDecimal("500000"), new BigDecimal("1000000")));
    }

    @Test
    @DisplayName("UTC047 getRequest: Sales views a warranty price request for both eyes")
    void getRequestShowsWarrantyToAssignedSales() {
        givenSalesAssignment(true);
        warranty.setEye(WarrantyEye.BOTH);
        givenRequest(ApprovalRequestType.WARRANTY_PRICE);

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.target().dealerId()).isEqualTo(7L);
        assertThat(response.warrantyDetail()).isEqualTo(new ApprovalRequestResponse.WarrantyDetail(
                20L, "WR-20", null, "RX-100", List.of("R", "L"), null,
                new BigDecimal("65"), new BigDecimal("68")));
    }

    @Test
    @DisplayName("UTC048 getRequest: Director views a warranty price request for one eye")
    void getRequestShowsWarrantyToDirector() {
        warranty.setWarrantyResult(WarrantyResult.CHARGEABLE);
        when(warrantyTicketRepository.findByRxOrderId(100L))
                .thenReturn(Optional.of(WarrantyTicket.builder().ticketCode("WT-10").build()));
        givenRequest(ApprovalRequestType.WARRANTY_PRICE);

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.warrantyDetail()).isEqualTo(new ApprovalRequestResponse.WarrantyDetail(
                20L, "WR-20", "WT-10", "RX-100", List.of("R"), "CHARGEABLE",
                new BigDecimal("65"), new BigDecimal("68")));
    }

    @Test
    @DisplayName("UTC049 getRequest: closed request shows the close reason")
    void getRequestShowsCloseReason() {
        ApprovalRequest request = givenRequest(ApprovalRequestType.DEALER_DISCOUNT);
        request.setStatus(ApprovalStatus.CLOSED);
        request.setDecisionNote("The dealer was deactivated.");

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.status()).isEqualTo(ApprovalStatus.CLOSED);
        assertThat(response.closedReason()).isEqualTo("The dealer was deactivated.");
        assertThat(response.decisionNote()).isNull();
    }

    @Test
    @DisplayName("UTC050 getRequest: request does not exist")
    void getRequestRejectsUnknownRequest() {
        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC051 getRequest: Sales is not assigned to the dealer")
    void getRequestRejectsUnassignedSales() {
        givenSalesAssignment(false);
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC052 getRequest: user is neither Sales nor allowed to review")
    void getRequestRejectsOtherRoles() {
        signIn(accountant, "ROLE_CS");
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC053 getRequest: Sales views a request without a target")
    void getRequestRejectsSalesWithoutTarget() {
        signIn(sales, "ROLE_SALES");
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT).setDealer(null);

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC054 getRequest: only the last five other requests are shown")
    void getRequestLimitsRecentDecisions() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT);
        givenOtherRequestsOfDealer(LongStream.rangeClosed(61, 66).mapToObj(id -> {
            ApprovalRequest other = request(ApprovalRequestType.DEALER_DISCOUNT);
            other.setId(id);
            return other;
        }).toList());

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.recentDecisions()).extracting(ApprovalRequestResponse.RecentDecision::id)
                .containsExactly(61L, 62L, 63L, 64L, 65L);
        assertThat(response.recentDecisions().get(0).decidedBy()).isNull();
    }

    @Test
    @DisplayName("UTC055 getRequest: Director views a request without a target")
    void getRequestWithoutTargetShowsNoDetail() {
        givenRequest(ApprovalRequestType.DEALER_DISCOUNT).setDealer(null);

        ApprovalRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.target()).isEqualTo(
                new ApprovalRequestResponse.Target(null, null, null, null, null, false, false, null, null));
        assertThat(response.dealerDetail()).isNull();
        assertThat(response.recentDecisions()).isEmpty();
    }

    // ---- set-up ----

    /** Request 70, version 1, pending; only the target of its type is set. */
    private ApprovalRequest request(ApprovalRequestType type) {
        ApprovalRequest request = ApprovalRequest.builder().id(REQUEST_ID).requestCode("AP-70").version(1)
                .requestType(type).status(ApprovalStatus.PENDING).requestedBy(sales)
                .requestedValue(new BigDecimal("68")).permittedValue(new BigDecimal("65")).build();
        switch (type) {
            case NEW_DEALER_TERMS, DEALER_DISCOUNT -> request.setDealer(dealer);
            case ORDER_DISCOUNT -> request.setRxOrder(order);
            case WARRANTY_PRICE -> request.setWarrantyRequest(warranty);
        }
        return request;
    }

    private ApprovalRequest givenRequest(ApprovalRequestType type) {
        ApprovalRequest request = request(type);
        when(repository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    private void givenOtherRequestsOfDealer(List<ApprovalRequest> requests) {
        lenient().when(repository.findAll(anySpecification(), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(requests, call.getArgument(1), requests.size()));
    }

    private void givenBranch(User account) {
        when(branchRepository.findByDealerIdOrderByBranchCodeAsc(7L)).thenReturn(List.of(
                Branch.builder().id(9L).branchCode("BR-01").name("Branch A").user(account).build()));
    }

    private void givenSalesAssignment(boolean assigned) {
        signIn(sales, "ROLE_SALES");
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(7L, 5L))
                .thenReturn(assigned);
    }

    private void givenSalesOfDealer(boolean assigned) {
        givenSalesAssignment(assigned);
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
    }

    private static void signIn(User user, String... authorities) {
        UserPrincipal principal = UserPrincipal.builder().id(user.getId()).username(user.getUsername())
                .authorities(Stream.of(authorities).map(SimpleGrantedAuthority::new).toList()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @SuppressWarnings("unchecked")
    private static Specification<ApprovalRequest> anySpecification() {
        return any(Specification.class);
    }

    // ---- calls ----

    private ApprovalRequestResponse approve(String note) {
        ReviewApprovalRequest input = new ReviewApprovalRequest();
        input.setNote(note);
        input.setVersion(1);
        return service.approve(REQUEST_ID, input);
    }

    private ApprovalRequestResponse reject(String reason) {
        RejectRequest input = new RejectRequest();
        input.setReason(reason);
        input.setVersion(1);
        return service.reject(REQUEST_ID, input);
    }

    private ApprovalRequestResponse createDiscountRequest(String discountPercent, String reason) {
        return service.createDealerDiscountRequest(
                new CreateDealerDiscountRequest(7L, new BigDecimal(discountPercent), reason));
    }

    // ---- checks ----

    private static void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    private void assertNothingDecided() {
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(emailService);
    }

    /** The target no longer waits for a decision: the request is closed and nothing else is saved. */
    private void assertTargetChanged(ThrowingCallable call) {
        assertError(call, ErrorCode.APPROVAL_REQUEST_STATE_CHANGED);

        verify(staleRequestCloser).closeApprovalRequest(REQUEST_ID);
        verifyNoInteractions(dealerRepository, rxOrderRepository, warrantyRequestRepository);
        assertNothingDecided();
    }

    private void assertDecided(ApprovalRequestResponse response, ApprovalStatus status, String note) {
        assertThat(response.id()).isEqualTo(REQUEST_ID);
        assertThat(response.status()).isEqualTo(status);
        assertThat(response.decidedBy()).isEqualTo(new ApprovalRequestResponse.UserRef(30L, "director"));
        assertThat(response.decidedAt()).isNotNull();
        assertThat(response.decisionNote()).isEqualTo(note);
        verify(repository).saveAndFlush(any());
    }

    private void assertOrderReturned(String reason) {
        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.getHoldReason()).isNull();
        verify(orderStateMachineService).transition(100L, OrderStatusCode.RETURNED, reason, 30L);
    }

    private void assertEmailsSent(String subject, String body) {
        verify(emailService).send(SALES_EMAIL, subject, body, false);
        verify(emailService).send(ACCOUNTANT_EMAIL, subject, body, false);
        Mockito.verifyNoMoreInteractions(emailService);
    }

    private void assertPendingRequest(ApprovalRequest saved, String reason) {
        assertThat(saved.getRequestCode()).isEqualTo("AP-71");
        assertThat(saved.getDealer()).isSameAs(dealer);
        assertThat(saved.getRequestedValue()).isEqualByComparingTo("68");
        assertThat(saved.getPermittedValue()).isEqualByComparingTo("65");
        assertThat(saved.getReason()).isEqualTo(reason);
        assertThat(saved.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(saved.getRequestedBy()).isSameAs(sales);
    }

    private static void assertPendingCounts(ApprovalRequestPageResponse response,
            long newDealer, long dealerDiscount, long orderDiscount, long warrantyPrice) {
        assertThat(response.pendingByType()).containsExactly(
                new ApprovalRequestPageResponse.PendingByType(ApprovalRequestType.NEW_DEALER_TERMS, newDealer),
                new ApprovalRequestPageResponse.PendingByType(ApprovalRequestType.DEALER_DISCOUNT, dealerDiscount),
                new ApprovalRequestPageResponse.PendingByType(ApprovalRequestType.ORDER_DISCOUNT, orderDiscount),
                new ApprovalRequestPageResponse.PendingByType(ApprovalRequestType.WARRANTY_PRICE, warrantyPrice));
    }
}
