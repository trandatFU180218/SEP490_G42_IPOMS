package vn.ipoms.service.approval;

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
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.approval.ApproveCreditRequest;
import vn.ipoms.dto.request.approval.CreateCreditLimitRequest;
import vn.ipoms.dto.request.approval.CreditRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.response.approval.CreditRequestPageResponse;
import vn.ipoms.dto.response.approval.CreditRequestResponse;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.approval.impl.CreditRequestServiceImpl;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.OrderStateMachineService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests of CreditRequestServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class CreditRequestServiceImplTest {

    private static final Long DEALER_ID = 1L;
    private static final Long REQUEST_ID = 80L;
    private static final Long ORDER_ID = 100L;
    private static final Long FILE_ID = 7L;
    private static final Long SALES_ID = 10L;
    private static final Long DECIDER_ID = 20L;
    private static final LocalDateTime REQUESTED_AT = LocalDateTime.of(2026, 12, 10, 9, 0);
    private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);

    @Mock private CreditRequestRepository creditRequestRepository;
    @Mock private ApprovalRequestRepository approvalRequestRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private CreditCalculationService creditCalculationService;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private UserRepository userRepository;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private StaleRequestCloser staleRequestCloser;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private FileStorageService fileStorageService;

    @InjectMocks private CreditRequestServiceImpl service;

    private Dealer dealer;

    @BeforeEach
    void setUp() {
        dealer = Dealer.builder().id(DEALER_ID).dealerCode("41001").name("Sao Mai Optical")
                .status(DealerStatus.ACTIVE).creditLimit(vnd(5_000_000)).build();
        lenient().when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        lenient().when(creditCalculationService.calculate(DEALER_ID, false)).thenReturn(credit(1));
        lenient().when(codeGeneratorService.nextCode(CodeType.CR)).thenReturn("CR-2612-001");
        lenient().when(userRepository.getReferenceById(SALES_ID)).thenReturn(user(SALES_ID, "sales"));
        lenient().when(userRepository.getReferenceById(DECIDER_ID)).thenReturn(user(DECIDER_ID, "accountant"));
        lenient().when(creditRequestRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(creditRequestRepository.findAll(anySpec(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- createCreditLimitRequest ----------

    @Test
    @DisplayName("UTC001 createCreditLimitRequest: assigned Sales asks for a higher limit")
    void createsARaiseLimitRequest() {
        signInAssignedSales();

        CreditRequestResponse response = service.createCreditLimitRequest(proposal(10_000_000));

        CreditRequest saved = savedRequest();
        assertThat(saved.getRequestCode()).isEqualTo("CR-2612-001");
        assertThat(saved.getDealer()).isSameAs(dealer);
        assertThat(saved.getRequestType()).isEqualTo(CreditRequestType.RAISE_LIMIT);
        assertThat(saved.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(saved.getProposedLimit()).isEqualByComparingTo("10000000");
        assertThat(saved.getReason()).isEqualTo("Business expansion");
        assertThat(saved.getRequestedBy().getId()).isEqualTo(SALES_ID);
        assertThat(saved.getSnapCreditLimit()).isEqualByComparingTo("5000000");
        assertThat(saved.getSnapCurrentDebt()).isEqualByComparingTo("1000000");
        assertThat(saved.getSnapOpenOrders()).isEqualByComparingTo("500000");
        assertThat(saved.getSnapCreditUsed()).isEqualByComparingTo("1500000");
        assertThat(saved.getSnapOverdueCount()).isEqualTo(1);
        assertThat(saved.getSnapOverdueAmount()).isEqualByComparingTo("300000");
        assertThat(response.requestCode()).isEqualTo("CR-2612-001");
        assertThat(response.snapshot().availableCredit()).isEqualByComparingTo("3500000");
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
    }

    @Test
    @DisplayName("UTC002 createCreditLimitRequest: proposed limit equals the current limit")
    void refusesTheCurrentLimit() {
        signInAssignedSales();

        assertError(() -> service.createCreditLimitRequest(proposal(5_000_000)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC003 createCreditLimitRequest: proposed limit equals the maximum")
    void acceptsTheMaximumLimit() {
        signInAssignedSales();
        parameter("MAX_CREDIT_LIMIT", "500000000");

        CreditRequestResponse response = service.createCreditLimitRequest(proposal(500_000_000));

        assertThat(response.proposedLimit()).isEqualByComparingTo("500000000");
        assertThat(savedRequest().getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    @Test
    @DisplayName("UTC004 createCreditLimitRequest: proposed limit is 1 VND above the maximum")
    void refusesALimitAboveTheMaximum() {
        signInAssignedSales();
        parameter("MAX_CREDIT_LIMIT", "500000000");

        assertError(() -> service.createCreditLimitRequest(proposal(500_000_001)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC005 createCreditLimitRequest: dealer is not Active")
    void refusesAnInactiveDealerOnCreate() {
        signInAssignedSales();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertError(() -> service.createCreditLimitRequest(proposal(10_000_000)), ErrorCode.DEALER_NOT_ACTIVE);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC006 createCreditLimitRequest: a raise request is already pending")
    void refusesASecondPendingRequest() {
        signInAssignedSales();
        when(creditRequestRepository.existsByDealerIdAndRequestTypeAndStatus(
                DEALER_ID, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING)).thenReturn(true);

        assertError(() -> service.createCreditLimitRequest(proposal(10_000_000)), ErrorCode.CREDIT_REQUEST_PENDING);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC007 createCreditLimitRequest: Sales is not assigned to the dealer")
    void refusesAnUnassignedSalesOnCreate() {
        signIn("SALES", SALES_ID);

        assertError(() -> service.createCreditLimitRequest(proposal(10_000_000)), ErrorCode.RESOURCE_NOT_FOUND);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC008 createCreditLimitRequest: dealer does not exist")
    void refusesAnUnknownDealerOnCreate() {
        signIn("SALES", SALES_ID);
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.empty());

        assertError(() -> service.createCreditLimitRequest(proposal(10_000_000)), ErrorCode.RESOURCE_NOT_FOUND);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC009 createCreditLimitRequest: user is not signed in")
    void refusesAnAnonymousUserOnCreate() {
        assertError(() -> service.createCreditLimitRequest(proposal(10_000_000)), ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(dealerRepository);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC010 createCreditLimitRequest: maximum parameter is not a number")
    void usesTheDefaultMaximumWhenTheParameterIsInvalid() {
        signInAssignedSales();
        parameter("MAX_CREDIT_LIMIT", "abc");

        assertError(() -> service.createCreditLimitRequest(proposal(500_000_001)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        assertNothingSaved();
    }

    // ---------- approve ----------

    @Test
    @DisplayName("UTC011 approve: held order is released from the credit hold only")
    void approvesTheReleaseOfAHeldOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldDiscount(true);
        CreditRequest request = stored(release(order));

        CreditRequestResponse response = service.approve(REQUEST_ID, approval(null));

        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isTrue();
        verify(rxOrderRepository).save(order);
        assertDecision(request, ApprovalStatus.APPROVED, "OK");
        verify(creditRequestRepository).saveAndFlush(request);
        assertThat(response.status()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(response.heldOrder().holdReasons()).containsExactly("DISCOUNT");
        assertThat(response.releasedOrderCodes()).isEmpty();
        verify(creditCalculationService, never()).releaseHeldOrders(any());
    }

    @Test
    @DisplayName("UTC012 approve: order is no longer on credit hold")
    void refusesAnOrderThatIsNoLongerHeld() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldCredit(false);
        stored(release(order));

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "RX-100", "Pending");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        verify(rxOrderRepository, never()).save(any());
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC013 approve: held order is Cancelled")
    void refusesACancelledOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setOrderStatus(status(OrderStatusCode.CANCELLED, "Cancelled"));
        stored(release(order));

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "RX-100", "Cancelled");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        assertThat(order.isHoldCredit()).isTrue();
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC014 approve: held order is Returned")
    void refusesAReturnedOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setOrderStatus(status(OrderStatusCode.RETURNED, "Returned"));
        stored(release(order));

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "RX-100", "Returned");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        assertThat(order.isHoldCredit()).isTrue();
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC015 approve: release request has no order")
    void refusesAReleaseRequestWithoutOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(release(null));

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "", "");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC016 approve: raise without an approved limit uses the proposed limit")
    void approvesTheProposedLimit() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = stored(raise());

        CreditRequestResponse response = service.approve(REQUEST_ID, approval(null));

        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("10000000");
        assertThat(dealer.getUpdatedBy()).isEqualTo(DECIDER_ID);
        verify(dealerRepository).save(dealer);
        assertThat(request.getApprovedLimit()).isEqualByComparingTo("10000000");
        assertDecision(request, ApprovalStatus.APPROVED, "OK");
        assertThat(response.approvedLimit()).isEqualByComparingTo("10000000");
        assertThat(response.releasedOrderCodes()).isEmpty();
    }

    @Test
    @DisplayName("UTC017 approve: decider sets another limit and held orders are released")
    void approvesAnotherLimitAndReturnsTheReleasedOrders() {
        signIn("DIRECTOR", DECIDER_ID);
        CreditRequest request = stored(raise());
        when(creditCalculationService.releaseHeldOrders(DEALER_ID)).thenReturn(List.of(
                RxOrder.builder().orderCode("RX-101").build(), RxOrder.builder().orderCode("RX-102").build()));

        CreditRequestResponse response = service.approve(REQUEST_ID, approval(8_000_000L));

        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("8000000");
        assertThat(request.getProposedLimit()).isEqualByComparingTo("10000000");
        assertThat(request.getApprovedLimit()).isEqualByComparingTo("8000000");
        assertThat(response.releasedOrderCodes()).containsExactly("RX-101", "RX-102");
    }

    @Test
    @DisplayName("UTC018 approve: approved limit is 1 VND below the minimum")
    void refusesALimitBelowTheMinimum() {
        assertLimitRefused(4_999_999L);
    }

    @Test
    @DisplayName("UTC019 approve: approved limit equals the minimum")
    void acceptsTheMinimumLimit() {
        assertLimitAccepted(5_000_000L);
    }

    @Test
    @DisplayName("UTC020 approve: approved limit equals the maximum")
    void acceptsTheMaximumLimitOnApprove() {
        assertLimitAccepted(500_000_000L);
    }

    @Test
    @DisplayName("UTC021 approve: approved limit is 1 VND above the maximum")
    void refusesALimitAboveTheMaximumOnApprove() {
        assertLimitRefused(500_000_001L);
    }

    @Test
    @DisplayName("UTC022 approve: raise has neither a proposed nor an approved limit")
    void refusesARaiseWithoutAnyLimit() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setProposedLimit(null);
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC023 approve: dealer of the raise is no longer Active")
    void refusesARaiseOfAnInactiveDealer() {
        signIn("ACCOUNTANT", DECIDER_ID);
        dealer.setStatus(DealerStatus.INACTIVE);
        CreditRequest request = stored(raise());

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.CREDIT_REQUEST_DEALER_NOT_ACTIVE);
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC024 approve: dealer of the raise does not exist")
    void refusesARaiseOfAnUnknownDealer() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.empty());

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.RESOURCE_NOT_FOUND);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC025 approve: outdated version")
    void refusesAnOutdatedVersionOnApprove() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setVersion(2);
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.STALE_DATA);
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC026 approve: request was already approved by another user")
    void refusesARequestDecidedByAnotherUser() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setStatus(ApprovalStatus.APPROVED);
        request.setVersion(2);
        request.setDecidedBy(user(30L, "director"));
        request.setDecidedAt(LocalDateTime.of(2026, 12, 11, 14, 30));
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.CREDIT_REQUEST_ALREADY_DECIDED,
                "credit request", "approved", "director", "2026-12-11T14:30");
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC027 approve: decided request has no decider and no decision time")
    void namesTheSystemWhenTheDeciderIsUnknown() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setStatus(ApprovalStatus.REJECTED);
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)), ErrorCode.CREDIT_REQUEST_ALREADY_DECIDED,
                "credit request", "rejected", "System", "");
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC028 approve: request was closed by the system")
    void refusesAClosedRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = release(heldOrder());
        request.setStatus(ApprovalStatus.CLOSED);
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "RX-100", "Pending");
        verifyNoInteractions(staleRequestCloser);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC029 approve: closed request has no order")
    void refusesAClosedRequestWithoutOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setStatus(ApprovalStatus.CLOSED);
        stored(request);

        assertError(() -> service.approve(REQUEST_ID, approval(null)),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "", "");
        verifyNoInteractions(staleRequestCloser);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC030 approve: request does not exist")
    void refusesAnUnknownRequestOnApprove() {
        assertError(() -> service.approve(999L, approval(null)), ErrorCode.RESOURCE_NOT_FOUND);
        assertNothingSaved();
    }

    // ---------- reject ----------

    @Test
    @DisplayName("UTC031 reject: held order is returned and its discount request is closed")
    void rejectsTheReleaseOfAHeldOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldDiscount(true);
        order.setHoldReason("Over limit");
        CreditRequest request = stored(release(order));
        ApprovalRequest discount = ApprovalRequest.builder().id(60L).status(ApprovalStatus.PENDING).build();
        when(approvalRequestRepository.findByRxOrderIdAndStatus(ORDER_ID, ApprovalStatus.PENDING))
                .thenReturn(List.of(discount));

        CreditRequestResponse response = service.reject(REQUEST_ID, rejection("Overdue debt"));

        assertThat(order.isHoldCredit()).isFalse();
        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(order.getHoldReason()).isNull();
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.RETURNED, "Overdue debt", DECIDER_ID);
        assertThat(discount.getStatus()).isEqualTo(ApprovalStatus.CLOSED);
        assertDecision(request, ApprovalStatus.REJECTED, "Overdue debt");
        assertThat(response.status()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(response.decisionNote()).isEqualTo("Overdue debt");
    }

    @Test
    @DisplayName("UTC032 reject: raise is rejected and the limit is unchanged")
    void rejectsARaise() {
        signIn("DIRECTOR", DECIDER_ID);
        CreditRequest request = stored(raise());

        service.reject(REQUEST_ID, rejection("Not eligible"));

        assertDecision(request, ApprovalStatus.REJECTED, "Not eligible");
        assertThat(request.getApprovedLimit()).isNull();
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
        verifyNoInteractions(orderStateMachineService, approvalRequestRepository);
    }

    @Test
    @DisplayName("UTC033 reject: order is no longer on credit hold")
    void refusesToRejectAnOrderThatIsNoLongerHeld() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldCredit(false);
        stored(release(order));

        assertError(() -> service.reject(REQUEST_ID, rejection("Overdue debt")),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "RX-100", "Pending");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        verifyNoInteractions(orderStateMachineService);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC034 reject: release request has no order")
    void refusesToRejectAReleaseRequestWithoutOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(release(null));

        assertError(() -> service.reject(REQUEST_ID, rejection("Overdue debt")),
                ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD, "", "");
        verify(staleRequestCloser).closeCreditRequest(REQUEST_ID);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC035 reject: outdated version")
    void refusesAnOutdatedVersionOnReject() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setVersion(2);
        stored(request);

        assertError(() -> service.reject(REQUEST_ID, rejection("Not eligible")), ErrorCode.STALE_DATA);
        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertNothingSaved();
    }

    @Test
    @DisplayName("UTC036 reject: request does not exist")
    void refusesAnUnknownRequestOnReject() {
        assertError(() -> service.reject(999L, rejection("Not eligible")), ErrorCode.RESOURCE_NOT_FOUND);
        assertNothingSaved();
    }

    // ---------- getRequests ----------

    @Test
    @DisplayName("UTC037 getRequests: Accountant sees the list and the pending count of each type")
    void listsTheRequestsForTheAccountant() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest release = release(heldOrder());
        CreditRequest raise = raise();
        raise.setId(81L);
        raise.setRequestCode("CR-2612-002");
        CreditRequest secondRaise = raise();
        when(creditRequestRepository.findAll(anySpec(), eq(FIRST_PAGE)))
                .thenReturn(new PageImpl<>(List.of(release, raise), FIRST_PAGE, 2));
        when(creditRequestRepository.findAll(anySpec())).thenReturn(List.of(release, raise, secondRaise));

        CreditRequestPageResponse response = service.getRequests(new CreditRequestFilter(), FIRST_PAGE);

        assertThat(response.content()).extracting(CreditRequestResponse::requestCode)
                .containsExactly("CR-2612-001", "CR-2612-002");
        assertThat(response.totalElements()).isEqualTo(2);
        assertThat(response.pendingByType()).containsExactly(
                new CreditRequestPageResponse.PendingByType(CreditRequestType.RELEASE_HELD_ORDER, 1),
                new CreditRequestPageResponse.PendingByType(CreditRequestType.RAISE_LIMIT, 2));
        CreditRequestResponse row = response.content().get(0);
        assertThat(row.current()).isNull();
        assertThat(row.pendingPayments()).isNull();
        assertThat(row.attachments()).isEmpty();
        assertThat(row.recentDecisions()).isEmpty();
        verifyNoInteractions(attachmentRepository);
    }

    @Test
    @DisplayName("UTC038 getRequests: Sales is limited to the dealers currently assigned")
    void limitsTheListToTheAssignedDealersOfTheSales() {
        signIn("SALES", SALES_ID);

        service.getRequests(new CreditRequestFilter(), FIRST_PAGE);

        CriteriaBuilder listCriteria = run(listSpec());
        verify(listCriteria).equal(any(), eq((Object) SALES_ID));
        verify(listCriteria).exists(any());
        CriteriaBuilder pendingCriteria = run(pendingSpec());
        verify(pendingCriteria).equal(any(), eq((Object) SALES_ID));
        verify(pendingCriteria).exists(any());
    }

    @Test
    @DisplayName("UTC039 getRequests: pending count ignores the status filter")
    void countsPendingRequestsWhateverTheStatusFilter() {
        signIn("DIRECTOR", DECIDER_ID);
        CreditRequestFilter filter = new CreditRequestFilter();
        filter.setDealerId(DEALER_ID);
        filter.setStatus(ApprovalStatus.APPROVED);

        CreditRequestPageResponse response = service.getRequests(filter, FIRST_PAGE);

        CriteriaBuilder listCriteria = run(listSpec());
        verify(listCriteria).equal(any(), eq((Object) DEALER_ID));
        verify(listCriteria).equal(any(), eq((Object) ApprovalStatus.APPROVED));
        verify(listCriteria, never()).exists(any());
        CriteriaBuilder pendingCriteria = run(pendingSpec());
        verify(pendingCriteria).equal(any(), eq((Object) DEALER_ID));
        verify(pendingCriteria).equal(any(), eq((Object) ApprovalStatus.PENDING));
        assertThat(response.content()).isEmpty();
        assertThat(response.pendingByType()).extracting(CreditRequestPageResponse.PendingByType::count)
                .containsExactly(0L, 0L);
    }

    @Test
    @DisplayName("UTC040 getRequests: sort column is not allowed")
    void refusesASortOutsideTheColumns() {
        signIn("ACCOUNTANT", DECIDER_ID);

        assertError(() -> service.getRequests(new CreditRequestFilter(),
                PageRequest.of(0, 20, Sort.by("reason"))), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(creditRequestRepository);
    }

    @Test
    @DisplayName("UTC041 getRequests: dealer account is refused")
    void refusesADealerAccountOnTheList() {
        signIn("DEALER", 40L);

        assertError(() -> service.getRequests(new CreditRequestFilter(), FIRST_PAGE), ErrorCode.FORBIDDEN);
        verifyNoInteractions(creditRequestRepository);
    }

    // ---------- getRequest ----------

    @Test
    @DisplayName("UTC042 getRequest: Accountant opens a release request with all its details")
    void showsAReleaseRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldDiscount(true);
        order.setBranch(Branch.builder().id(9L).name("Sao Mai Branch 1").build());
        order.setSalesEmployee(Employee.builder().id(3L).fullName("Tran Van Sales").build());
        order.setSubmittedAt(LocalDateTime.of(2026, 12, 10, 8, 30));
        order.setItems(new ArrayList<>(List.of(item(PairType.PAIR, 2), item(PairType.SINGLE, 1))));
        CreditRequest request = stored(release(order));
        Attachment file = attachment("application/pdf");
        file.setUploadedAt(REQUESTED_AT);
        when(attachmentRepository.findByCreditRequestIdOrderByUploadedAtAsc(REQUEST_ID)).thenReturn(List.of(file));
        CreditRequest earlier = earlierRequest(79L);
        earlier.setDecidedBy(user(30L, "director"));
        when(creditRequestRepository.findAll(anySpec(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(request, earlier)));

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.heldOrder()).isEqualTo(new CreditRequestResponse.OrderRef(ORDER_ID, "RX-100",
                vnd(4_000_000), true, true, "PENDING", List.of("OVER_LIMIT", "DISCOUNT"), "Sao Mai Branch 1",
                LocalDateTime.of(2026, 12, 10, 8, 30), 2));
        assertThat(response.dealer()).isEqualTo(
                new CreditRequestResponse.DealerRef(DEALER_ID, "41001", "Sao Mai Optical"));
        assertThat(response.salesName()).isEqualTo("Tran Van Sales");
        assertThat(response.current()).isEqualTo(new CreditRequestResponse.Snapshot(vnd(5_000_000), vnd(1_000_000),
                vnd(500_000), vnd(1_500_000), vnd(3_500_000), 1, vnd(300_000)));
        assertThat(response.pendingPayments()).isEqualByComparingTo("200000");
        assertThat(response.dealerOverdue()).isTrue();
        assertThat(response.attachments()).containsExactly(new CreditRequestResponse.AttachmentRef(FILE_ID,
                "proposal.pdf", "application/pdf", 1024, REQUESTED_AT, "/api/v1/credit-requests/80/attachments/7"));
        assertThat(response.recentDecisions()).extracting(CreditRequestResponse.RecentDecision::id)
                .containsExactly(79L);
        assertThat(response.recentDecisions().get(0).decidedBy()).isEqualTo("director");
    }

    @Test
    @DisplayName("UTC043 getRequest: Director opens a raise request")
    void showsARaiseRequestToTheDirector() {
        signIn("DIRECTOR", DECIDER_ID);
        stored(raise());
        when(employeeRepository.findByUserId(SALES_ID))
                .thenReturn(Optional.of(Employee.builder().id(4L).fullName("Le Thi Sales").build()));

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.type()).isEqualTo(CreditRequestType.RAISE_LIMIT);
        assertThat(response.heldOrder()).isNull();
        assertThat(response.proposedLimit()).isEqualByComparingTo("10000000");
        assertThat(response.salesName()).isEqualTo("Le Thi Sales");
        assertThat(response.requestedBy()).isEqualTo(new CreditRequestResponse.UserRef(SALES_ID, "sales"));
        assertThat(response.decidedBy()).isNull();
        verifyNoInteractions(salesAssignmentRepository);
    }

    @Test
    @DisplayName("UTC044 getRequest: assigned Sales opens a request; the requester has no employee")
    void showsTheUsernameWhenTheRequesterHasNoEmployee() {
        signInAssignedSales();
        stored(raise());

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.id()).isEqualTo(REQUEST_ID);
        assertThat(response.salesName()).isEqualTo("sales");
    }

    @Test
    @DisplayName("UTC045 getRequest: Sales is not assigned to the dealer")
    void hidesTheRequestOfAnotherSales() {
        signIn("SALES", SALES_ID);
        stored(raise());

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC046 getRequest: request closed by the system shows the closing reason")
    void showsTheReasonOfAClosedRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);
        RxOrder order = heldOrder();
        order.setHoldCredit(false);
        CreditRequest request = release(order);
        request.setStatus(ApprovalStatus.CLOSED);
        request.setDecisionNote("Auto-released: back within the credit limit");
        stored(request);
        when(creditCalculationService.calculate(DEALER_ID, false)).thenReturn(credit(0));

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.closedReason()).isEqualTo("Auto-released: back within the credit limit");
        assertThat(response.decisionNote()).isNull();
        assertThat(response.heldOrder().holdReasons()).isEmpty();
        assertThat(response.heldOrder().branchName()).isNull();
        assertThat(response.salesName()).isNull();
        assertThat(response.dealerOverdue()).isFalse();
    }

    @Test
    @DisplayName("UTC047 getRequest: release request has no order")
    void showsAReleaseRequestWithoutOrder() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(release(null));

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.heldOrder()).isNull();
        assertThat(response.salesName()).isNull();
    }

    @Test
    @DisplayName("UTC048 getRequest: raise request has no requester")
    void showsARaiseRequestWithoutRequester() {
        signIn("ACCOUNTANT", DECIDER_ID);
        CreditRequest request = raise();
        request.setRequestedBy(null);
        stored(request);

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.requestedBy()).isNull();
        assertThat(response.salesName()).isNull();
    }

    @Test
    @DisplayName("UTC049 getRequest: at most five recent requests are shown")
    void showsAtMostFiveRecentRequests() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());
        when(creditRequestRepository.findAll(anySpec(), any(Pageable.class))).thenReturn(new PageImpl<>(
                LongStream.of(79, 78, 77, 76, 75, 74).mapToObj(this::earlierRequest).toList()));

        CreditRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.recentDecisions()).extracting(CreditRequestResponse.RecentDecision::id)
                .containsExactly(79L, 78L, 77L, 76L, 75L);
        assertThat(response.recentDecisions().get(0).decidedBy()).isNull();
        verify(creditRequestRepository).findAll(anySpec(),
                eq(PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "requestedAt"))));
    }

    @Test
    @DisplayName("UTC050 getRequest: request does not exist")
    void refusesAnUnknownRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);

        assertError(() -> service.getRequest(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC051 getRequest: dealer account is refused")
    void refusesADealerAccountOnTheDetail() {
        signIn("DEALER", 40L);

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.FORBIDDEN);
        verifyNoInteractions(creditRequestRepository);
    }

    // ---------- loadAttachment ----------

    @Test
    @DisplayName("UTC052 loadAttachment: Accountant opens a PDF file")
    void loadsAPdfForTheAccountant() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());
        storedFile("application/pdf");
        Resource content = new ByteArrayResource(new byte[] {1, 2, 3});
        when(fileStorageService.load("credit-requests/80/proposal.pdf")).thenReturn(content);

        CreditRequestService.AttachmentContent result = service.loadAttachment(REQUEST_ID, FILE_ID);

        assertThat(result.content()).isSameAs(content);
        assertThat(result.name()).isEqualTo("proposal.pdf");
        assertThat(result.mediaType()).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("UTC053 loadAttachment: assigned Sales opens a file whose type is in upper case")
    void loadsAnImageForTheAssignedSales() {
        signInAssignedSales();
        stored(raise());
        storedFile("IMAGE/PNG");

        assertThat(service.loadAttachment(REQUEST_ID, FILE_ID).mediaType()).isEqualTo("IMAGE/PNG");
        verify(fileStorageService).load("credit-requests/80/proposal.pdf");
    }

    @Test
    @DisplayName("UTC054 loadAttachment: Sales is not assigned to the dealer")
    void refusesTheFileOfAnotherSales() {
        signIn("SALES", SALES_ID);
        stored(raise());

        assertFileRefused(ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(attachmentRepository);
    }

    @Test
    @DisplayName("UTC055 loadAttachment: request does not exist")
    void refusesTheFileOfAnUnknownRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);

        assertFileRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC056 loadAttachment: file does not belong to the request")
    void refusesAFileOfAnotherRequest() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());

        assertFileRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC057 loadAttachment: file has no media type")
    void refusesAFileWithoutMediaType() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());
        storedFile(null);

        assertFileRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC058 loadAttachment: media type is not allowed")
    void refusesAMediaTypeThatIsNotAllowed() {
        signIn("ACCOUNTANT", DECIDER_ID);
        stored(raise());
        storedFile("text/html");

        assertFileRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC059 loadAttachment: CS account is refused")
    void refusesACsAccountOnTheFile() {
        signIn("CS", 50L);

        assertFileRefused(ErrorCode.FORBIDDEN);
        verifyNoInteractions(creditRequestRepository);
    }

    // ---------- helpers ----------

    private void assertLimitAccepted(long approvedLimit) {
        signIn("ACCOUNTANT", DECIDER_ID);
        parameter("MIN_CREDIT_LIMIT", "5000000");
        parameter("MAX_CREDIT_LIMIT", "500000000");
        CreditRequest request = stored(raise());

        service.approve(REQUEST_ID, approval(approvedLimit));

        assertThat(dealer.getCreditLimit()).isEqualByComparingTo(vnd(approvedLimit));
        assertThat(request.getApprovedLimit()).isEqualByComparingTo(vnd(approvedLimit));
        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
    }

    private void assertLimitRefused(long approvedLimit) {
        signIn("ACCOUNTANT", DECIDER_ID);
        parameter("MIN_CREDIT_LIMIT", "5000000");
        parameter("MAX_CREDIT_LIMIT", "500000000");
        CreditRequest request = stored(raise());

        assertError(() -> service.approve(REQUEST_ID, approval(approvedLimit)),
                ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        assertThat(dealer.getCreditLimit()).isEqualByComparingTo("5000000");
        assertThat(request.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertNothingSaved();
    }

    private void assertFileRefused(ErrorCode expected) {
        assertError(() -> service.loadAttachment(REQUEST_ID, FILE_ID), expected);
        verifyNoInteractions(fileStorageService);
    }

    private static void assertDecision(CreditRequest request, ApprovalStatus status, String note) {
        assertThat(request.getStatus()).isEqualTo(status);
        assertThat(request.getDecisionNote()).isEqualTo(note);
        assertThat(request.getDecidedBy().getId()).isEqualTo(DECIDER_ID);
        assertThat(request.getDecidedAt()).isCloseTo(LocalDateTime.now(), within(1, ChronoUnit.MINUTES));
    }

    private void assertNothingSaved() {
        verify(creditRequestRepository, never()).saveAndFlush(any());
        verify(dealerRepository, never()).save(any());
    }

    private static void assertError(ThrowingCallable call, ErrorCode expected, Object... args) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, exception -> {
            assertThat(exception.getErrorCode()).isEqualTo(expected);
            assertThat(exception.getArgs()).containsExactly(args);
        });
    }

    private CreditRequest savedRequest() {
        ArgumentCaptor<CreditRequest> saved = ArgumentCaptor.forClass(CreditRequest.class);
        verify(creditRequestRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private Specification<CreditRequest> listSpec() {
        ArgumentCaptor<Specification<CreditRequest>> spec = ArgumentCaptor.captor();
        verify(creditRequestRepository).findAll(spec.capture(), any(Pageable.class));
        return spec.getValue();
    }

    private Specification<CreditRequest> pendingSpec() {
        ArgumentCaptor<Specification<CreditRequest>> spec = ArgumentCaptor.captor();
        verify(creditRequestRepository).findAll(spec.capture());
        return spec.getValue();
    }

    /** Builds the query of a specification on mocks, so that its conditions can be verified. */
    @SuppressWarnings("unchecked")
    private static CriteriaBuilder run(Specification<CreditRequest> spec) {
        CriteriaBuilder builder = mock(CriteriaBuilder.class, Answers.RETURNS_DEEP_STUBS);
        spec.toPredicate(mock(Root.class, Answers.RETURNS_DEEP_STUBS),
                mock(CriteriaQuery.class, Answers.RETURNS_DEEP_STUBS), builder);
        return builder;
    }

    private static Specification<CreditRequest> anySpec() {
        return ArgumentMatchers.any();
    }

    private static void signIn(String role, Long userId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(userId).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void signInAssignedSales() {
        signIn("SALES", SALES_ID);
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_ID))
                .thenReturn(true);
    }

    private void parameter(String key, String value) {
        when(systemParameterRepository.findByParamKey(key))
                .thenReturn(Optional.of(SystemParameter.builder().paramKey(key).paramValue(value).build()));
    }

    private CreditRequest stored(CreditRequest request) {
        when(creditRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    private void storedFile(String mediaType) {
        when(attachmentRepository.findByIdAndCreditRequestId(FILE_ID, REQUEST_ID))
                .thenReturn(Optional.of(attachment(mediaType)));
    }

    private static Attachment attachment(String mediaType) {
        return Attachment.builder().id(FILE_ID).fileName("proposal.pdf").fileSize(1024).mimeType(mediaType)
                .fileUrl("credit-requests/80/proposal.pdf").build();
    }

    private static CreateCreditLimitRequest proposal(long proposedLimit) {
        return new CreateCreditLimitRequest("RAISE_LIMIT", DEALER_ID, vnd(proposedLimit), " Business expansion ");
    }

    private static ApproveCreditRequest approval(Long approvedLimit) {
        ApproveCreditRequest input = new ApproveCreditRequest();
        input.setNote("OK");
        input.setApprovedLimit(approvedLimit == null ? null : vnd(approvedLimit));
        input.setVersion(1);
        return input;
    }

    private static RejectRequest rejection(String reason) {
        RejectRequest input = new RejectRequest();
        input.setReason(reason);
        input.setVersion(1);
        return input;
    }

    private CreditRequest raise() {
        return request(CreditRequestType.RAISE_LIMIT).proposedLimit(vnd(10_000_000))
                .requestedBy(user(SALES_ID, "sales")).build();
    }

    private CreditRequest release(RxOrder order) {
        return request(CreditRequestType.RELEASE_HELD_ORDER).rxOrder(order).build();
    }

    private CreditRequest earlierRequest(long id) {
        return CreditRequest.builder().id(id).requestCode("CR-" + id).status(ApprovalStatus.APPROVED)
                .requestType(CreditRequestType.RAISE_LIMIT).build();
    }

    private CreditRequest.CreditRequestBuilder request(CreditRequestType type) {
        return CreditRequest.builder().id(REQUEST_ID).requestCode("CR-2612-001").dealer(dealer).requestType(type)
                .status(ApprovalStatus.PENDING).requestedAt(REQUESTED_AT).version(1)
                .snapCreditLimit(vnd(5_000_000)).snapCurrentDebt(vnd(1_000_000)).snapOpenOrders(vnd(500_000))
                .snapCreditUsed(vnd(1_500_000)).snapOverdueCount(1L).snapOverdueAmount(vnd(300_000));
    }

    private RxOrder heldOrder() {
        return RxOrder.builder().id(ORDER_ID).orderCode("RX-100").dealer(dealer).totalAmount(vnd(4_000_000))
                .orderStatus(status(OrderStatusCode.PENDING, "Pending")).holdCredit(true).build();
    }

    private static OrderItem item(PairType pairType, int quantity) {
        return OrderItem.builder().pairType(pairType).quantity(quantity).build();
    }

    private static OrderStatus status(OrderStatusCode code, String name) {
        return OrderStatus.builder().id(code.getId()).code(code.name()).name(name).build();
    }

    private static User user(Long id, String username) {
        return User.builder().id(id).username(username).build();
    }

    private static CreditStatusResponse credit(long overdueCount) {
        return CreditStatusResponse.builder().dealerId(DEALER_ID).creditLimit(vnd(5_000_000))
                .currentDebt(vnd(1_000_000)).openOrders(vnd(500_000)).creditUsed(vnd(1_500_000))
                .availableCredit(vnd(3_500_000)).pendingPayments(vnd(200_000)).overdueCount(overdueCount)
                .overdueAmount(vnd(overdueCount * 300_000)).build();
    }

    private static BigDecimal vnd(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
