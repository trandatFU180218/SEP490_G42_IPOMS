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
                mock(AttachmentRepository.class), mock(CodeGeneratorService.class), employees);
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
}
