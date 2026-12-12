package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.approval.CreditRequestFilter;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.approval.StaleRequestCloser;
import vn.ipoms.service.approval.impl.CreditRequestServiceImpl;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.OrderStateMachineService;

/** Regression tests of the Accountant use cases (credit requests, paging); each test names the rule it guards. */
class AccountantUcRegressionTest {
    private final CreditRequestRepository credits = mock(CreditRequestRepository.class);
    private final DealerRepository dealers = mock(DealerRepository.class);
    private final CreditCalculationService calc = mock(CreditCalculationService.class);
    private final StaleRequestCloser closer = mock(StaleRequestCloser.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SalesAssignmentRepository assignments = mock(SalesAssignmentRepository.class);
    private final vn.ipoms.infrastructure.storage.FileStorageService storage =
            mock(vn.ipoms.infrastructure.storage.FileStorageService.class);
    private final AttachmentRepository attachments = mock(AttachmentRepository.class);
    private final vn.ipoms.repository.account.EmployeeRepository employees =
            mock(vn.ipoms.repository.account.EmployeeRepository.class);

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @SuppressWarnings("unchecked")
    private CreditRequestServiceImpl creditService() {
        when(calc.calculate(any(), eq(false))).thenReturn(CreditStatusResponse.builder()
                .creditLimit(BigDecimal.TEN).currentDebt(BigDecimal.ZERO).openOrders(BigDecimal.ZERO)
                .creditUsed(BigDecimal.ZERO).availableCredit(BigDecimal.TEN).overdueCount(0).build());
        when(credits.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        when(users.getReferenceById(any())).thenReturn(User.builder().id(5L).username("acc").build());
        return new CreditRequestServiceImpl(credits, mock(ApprovalRequestRepository.class), dealers,
                assignments, calc, mock(vn.ipoms.repository.order.RxOrderRepository.class),
                mock(OrderStateMachineService.class), users, mock(SystemParameterRepository.class), closer,
                attachments, mock(CodeGeneratorService.class), employees, storage);
    }

    private static void signIn(String role, Long dealerId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(5L).dealerId(dealerId).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private static CreditRequest request(Dealer dealer, CreditRequestType type, ApprovalStatus status, RxOrder order) {
        return CreditRequest.builder().id(11L).requestCode("CR-1").dealer(dealer).requestType(type).status(status)
                .rxOrder(order).proposedLimit(BigDecimal.valueOf(20_000_000)).version(0)
                .snapCreditLimit(BigDecimal.TEN).snapCreditUsed(BigDecimal.ZERO).snapOverdueCount(0L).build();
    }

    /** Permission Matrix "Credit request | View": a Dealer Head Office account is refused, list and detail. */
    @Test
    @SuppressWarnings("unchecked")
    void dealerAccountCannotReadCreditRequests() {
        var service = creditService();
        signIn("DEALER", 7L);
        Dealer other = Dealer.builder().id(99L).dealerCode("99").name("Other").status(DealerStatus.ACTIVE).build();
        var foreign = request(other, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null);
        when(credits.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(foreign)));
        when(credits.findById(11L)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.getRequests(new CreditRequestFilter(), PageRequest.of(0, 20)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> service.getRequest(11L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(credits, never()).findById(any());
    }

    /** GBR-SL-33: a Sales opens only requests of a dealer currently assigned to them; others answer 404. */
    @Test
    void salesCannotOpenRequestOfUnassignedDealer() {
        var service = creditService();
        signIn("SALES", null);
        Dealer other = Dealer.builder().id(99L).dealerCode("99").name("Other").status(DealerStatus.ACTIVE).build();
        when(credits.findById(11L)).thenReturn(Optional.of(
                request(other, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null)));
        when(assignments.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(99L, 5L)).thenReturn(false);

        assertThatThrownBy(() -> service.getRequest(11L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    /** The Director reads every credit request without a Sales scope. */
    @Test
    void directorReadsAnyCreditRequest() {
        var service = creditService();
        signIn("DIRECTOR", null);
        Dealer other = Dealer.builder().id(99L).dealerCode("99").name("Other").status(DealerStatus.ACTIVE).build();
        when(credits.findById(11L)).thenReturn(Optional.of(
                request(other, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null)));

        assertThat(service.getRequest(11L).dealer().id()).isEqualTo(99L);
    }

    /** UC-AC-05 / GBR-AC-05: Sales column = Sales in charge of the held order, or the Sales who asked for the raise. */
    @Test
    void salesColumnFollowsTheRequestNotTheCurrentAssignment() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer dealer = Dealer.builder().id(7L).dealerCode("7").name("D").status(DealerStatus.ACTIVE).build();
        var orderSales = vn.ipoms.entity.account.Employee.builder().id(3L).fullName("Order Sales").build();
        RxOrder held = RxOrder.builder().id(31L).orderCode("RX-1").holdCredit(true).salesEmployee(orderSales)
                .orderStatus(vn.ipoms.entity.order.OrderStatus.builder().id(4L).code("ON_HOLD").build()).build();
        var release = request(dealer, CreditRequestType.RELEASE_HELD_ORDER, ApprovalStatus.PENDING, held);
        var raise = request(dealer, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null);
        raise.setId(12L);
        raise.setRequestedBy(User.builder().id(44L).username("sales44").build());
        when(credits.findById(11L)).thenReturn(Optional.of(release));
        when(credits.findById(12L)).thenReturn(Optional.of(raise));
        when(employees.findByUserId(44L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().id(4L).fullName("Requesting Sales").build()));
        when(assignments.findCurrentActiveSales(7L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().id(9L).fullName("Current Sales").build()));

        assertThat(service.getRequest(11L).salesName()).isEqualTo("Order Sales");
        assertThat(service.getRequest(12L).salesName()).isEqualTo("Requesting Sales");
    }

    /** GBR-AC-04: a raise is not approved for a dealer that is no longer Active (MSG-CM-24); the limit is unchanged. */
    @Test
    void raiseIsRefusedForInactiveDealer() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer inactive = Dealer.builder().id(7L).dealerCode("7").name("D").status(DealerStatus.INACTIVE)
                .creditLimit(BigDecimal.valueOf(10_000_000)).build();
        var raise = request(inactive, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null);
        when(credits.findById(11L)).thenReturn(Optional.of(raise));
        when(dealers.findByIdForUpdate(7L)).thenReturn(Optional.of(inactive));
        var input = new vn.ipoms.dto.request.approval.ApproveCreditRequest();
        input.setVersion(0);
        input.setApprovedLimit(BigDecimal.valueOf(15_000_000));

        assertThatThrownBy(() -> service.approve(11L, input)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.CREDIT_REQUEST_DEALER_NOT_ACTIVE);
        assertThat(inactive.getCreditLimit()).isEqualByComparingTo("10000000");
        assertThat(raise.getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    /**
     * UC-AC-07 Exc 5.1 vs 5.2: a request approved by someone else gives MSG-AC-22 (even with an old version), an order
     * no longer held gives MSG-AC-24 and closes the request.
     */
    @Test
    void alreadyDecidedAndNoLongerHeldHaveTheirOwnCodes() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer dealer = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).build();
        var input = new vn.ipoms.dto.request.approval.ApproveCreditRequest();
        input.setVersion(0);

        var decided = request(dealer, CreditRequestType.RELEASE_HELD_ORDER, ApprovalStatus.APPROVED, null);
        decided.setVersion(1);
        when(credits.findById(11L)).thenReturn(Optional.of(decided));
        assertThatThrownBy(() -> service.approve(11L, input)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.CREDIT_REQUEST_ALREADY_DECIDED);

        RxOrder cancelled = RxOrder.builder().id(31L).orderCode("RX-1").holdCredit(true)
                .orderStatus(vn.ipoms.entity.order.OrderStatus.builder().id(14L).code("CANCELLED").name("Cancelled")
                        .build()).build();
        var pending = request(dealer, CreditRequestType.RELEASE_HELD_ORDER, ApprovalStatus.PENDING, cancelled);
        when(credits.findById(11L)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.approve(11L, input)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD);
        verify(closer).closeCreditRequest(11L);
    }

    /** GBR-CM-21: the credit and payment request lists default to 20 rows per page. */
    @Test
    void defaultPageSizeOfCreditAndPaymentListsIsTwenty() throws Exception {
        var credit = vn.ipoms.controller.finance.CreditRequestController.class
                .getMethod("list", CreditRequestFilter.class, Pageable.class)
                .getParameters()[1].getAnnotation(org.springframework.data.web.PageableDefault.class);
        var payment = vn.ipoms.controller.finance.PaymentRequestController.class.getMethod("list",
                vn.ipoms.dto.request.finance.PaymentRequestFilter.class, Pageable.class)
                .getParameters()[1].getAnnotation(org.springframework.data.web.PageableDefault.class);
        assertThat(credit.size()).isEqualTo(20);
        assertThat(payment.size()).isEqualTo(20);
    }

    /** UC-AC-07 / GBR-AC-16: approving a raise returns the held orders the new limit released (MSG-AC-42). */
    @Test
    void approvedRaiseReturnsReleasedOrders() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer dealer = Dealer.builder().id(7L).dealerCode("7").name("D").status(DealerStatus.ACTIVE)
                .creditLimit(BigDecimal.valueOf(10_000_000)).build();
        var raise = request(dealer, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null);
        when(credits.findById(11L)).thenReturn(Optional.of(raise));
        when(credits.saveAndFlush(raise)).thenReturn(raise);
        when(dealers.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
        when(calc.releaseHeldOrders(7L)).thenReturn(List.of(RxOrder.builder().id(31L).orderCode("RX-HELD").build()));
        var input = new vn.ipoms.dto.request.approval.ApproveCreditRequest();
        input.setVersion(0);
        input.setApprovedLimit(BigDecimal.valueOf(15_000_000));

        var result = service.approve(11L, input);

        assertThat(result.status()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(result.releasedOrderCodes()).containsExactly("RX-HELD");
    }

    /**
     * UC-AC-07 Exc 5.2 / GBR-AC-16: a request the system closed because the order was released automatically gives
     * MSG-AC-24, not MSG-AC-22, for approve and for reject.
     */
    @Test
    void requestClosedByAutomaticReleaseGivesOrderNotHeld() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer dealer = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).build();
        RxOrder released = RxOrder.builder().id(31L).orderCode("RX-1").holdCredit(false)
                .orderStatus(vn.ipoms.entity.order.OrderStatus.builder().id(2L).code("PENDING").name("Pending").build())
                .build();
        var closed = request(dealer, CreditRequestType.RELEASE_HELD_ORDER, ApprovalStatus.CLOSED, released);
        closed.setDecisionNote("Auto-released: back within the credit limit");
        closed.setVersion(1);
        when(credits.findById(11L)).thenReturn(Optional.of(closed));
        var approve = new vn.ipoms.dto.request.approval.ApproveCreditRequest();
        approve.setVersion(0);
        var reject = new vn.ipoms.dto.request.approval.RejectRequest();
        reject.setVersion(0);
        reject.setReason("Over limit");

        assertThatThrownBy(() -> service.approve(11L, approve)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD);
        assertThatThrownBy(() -> service.reject(11L, reject)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD);
    }

    private static vn.ipoms.entity.common.Attachment proposal() {
        return vn.ipoms.entity.common.Attachment.builder().id(51L).fileName("proposal.pdf").mimeType("application/pdf")
                .fileUrl("credit/11/proposal.pdf").build();
    }

    /** UC-AC-06: the Accountant opens an attachment through the API; the detail gives that path, not the storage path. */
    @Test
    void accountantOpensCreditAttachmentThroughTheApi() {
        var service = creditService();
        signIn("ACCOUNTANT", null);
        Dealer dealer = Dealer.builder().id(7L).dealerCode("7").name("D").status(DealerStatus.ACTIVE).build();
        when(credits.findById(11L)).thenReturn(Optional.of(
                request(dealer, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null)));
        when(attachments.findByIdAndCreditRequestId(51L, 11L)).thenReturn(Optional.of(proposal()));
        when(attachments.findByCreditRequestIdOrderByUploadedAtAsc(11L)).thenReturn(List.of(proposal()));
        when(storage.load("credit/11/proposal.pdf")).thenReturn(new org.springframework.core.io.ByteArrayResource(new byte[] {1}));

        var file = service.loadAttachment(11L, 51L);

        assertThat(file.mediaType()).isEqualTo("application/pdf");
        assertThat(service.getRequest(11L).attachments()).singleElement()
                .satisfies(ref -> assertThat(ref.url()).isEqualTo("/api/v1/credit-requests/11/attachments/51"));
    }

    /** UC-AC-06: a dealer account is refused (403); a Sales not assigned to the dealer gets 404 (MSG-CM-24). */
    @Test
    void dealerAndUnassignedSalesCannotOpenCreditAttachment() {
        var service = creditService();
        Dealer dealer = Dealer.builder().id(7L).dealerCode("7").name("D").status(DealerStatus.ACTIVE).build();
        when(credits.findById(11L)).thenReturn(Optional.of(
                request(dealer, CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING, null)));
        when(attachments.findByIdAndCreditRequestId(51L, 11L)).thenReturn(Optional.of(proposal()));

        signIn("DEALER", 7L);
        assertThatThrownBy(() -> service.loadAttachment(11L, 51L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        signIn("SALES", null);
        when(assignments.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(7L, 5L)).thenReturn(false);
        assertThatThrownBy(() -> service.loadAttachment(11L, 51L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(storage, never()).load(any());
    }

    /** GBR-CM-21: the Credit Request List sorts only on its columns; another property is refused (400). */
    @Test
    void creditListRefusesSortOutsideItsColumns() {
        var service = creditService();
        signIn("ACCOUNTANT", null);

        service.getRequests(new CreditRequestFilter(), PageRequest.of(0, 20,
                org.springframework.data.domain.Sort.by("dealer.name")));
        assertThatThrownBy(() -> service.getRequests(new CreditRequestFilter(), PageRequest.of(0, 20,
                org.springframework.data.domain.Sort.by("reason")))).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }
}
