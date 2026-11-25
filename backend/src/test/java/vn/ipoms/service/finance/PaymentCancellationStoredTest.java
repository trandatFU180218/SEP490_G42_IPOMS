package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.audit.PaymentCancellationAudit;
import vn.ipoms.dto.request.finance.CancelPaymentRequest;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.impl.PaymentRequestServiceImpl;

/** GBR-SL-22 / UC-SL-17: who cancelled, when and why are stored on the request; the audit revision still gets the reason. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentCancellationStoredTest {
    private static final long SALES_USER = 4L;

    @Mock private PaymentCancellationAudit paymentCancellationAudit;
    @Mock private PaymentRequestRepository paymentRequestRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private AuthEventRepository authEventRepository;
    @Mock private CreditCalculationService creditCalculationService;
    @Mock private ExcelExporter excelExporter;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private CodeGeneratorService codeGeneratorService;

    @InjectMocks private PaymentRequestServiceImpl service;

    private final Dealer dealer = Dealer.builder().id(7L).dealerCode("D007").name("Dealer").build();
    private final User sales = User.builder().id(SALES_USER).username("sales04").build();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cancelStoresCancellerTimeAndReasonAndStillAudits() {
        PaymentRequest request = request(PaymentRequestStatus.WAITING_EVIDENCE);
        when(paymentRequestRepository.findDealerIdByRequestId(31L)).thenReturn(Optional.of(7L));
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(7L, SALES_USER)).thenReturn(true);
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
        when(paymentRequestRepository.findByIdForUpdate(31L)).thenReturn(Optional.of(request));
        when(paymentRequestRepository.saveAndFlush(any(PaymentRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(userRepository.getReferenceById(SALES_USER)).thenReturn(sales);
        when(userRepository.findById(SALES_USER)).thenReturn(Optional.of(sales));
        signIn("SALES");

        var response = service.cancelPaymentRequest(31L, new CancelPaymentRequest("  Dealer paid in cash  "));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED);
        assertThat(request.getCancelledAt()).isNotNull();
        assertThat(request.getCancelledBy()).isSameAs(sales);
        assertThat(request.getCancelReason()).isEqualTo("Dealer paid in cash");
        verify(paymentCancellationAudit).record("Dealer paid in cash");
        assertThat(response.cancelledBy()).isEqualTo("sales04");
        assertThat(response.cancelReason()).isEqualTo("Dealer paid in cash");
        assertThat(response.cancelledAt()).isEqualTo(request.getCancelledAt());
    }

    @Test
    void detailReadsTheStoredColumnsWithoutTheAuditRevision() {
        PaymentRequest request = request(PaymentRequestStatus.CANCELLED);
        request.setCancelledAt(java.time.LocalDateTime.of(2026, 11, 25, 10, 0));
        request.setCancelledBy(sales);
        request.setCancelReason("Duplicate request");
        when(paymentRequestRepository.findById(31L)).thenReturn(Optional.of(request));
        when(userRepository.findById(SALES_USER)).thenReturn(Optional.of(sales));
        signIn("ACCOUNTANT");

        var detail = service.getRequest(31L);

        assertThat(detail.cancelledBy()).isEqualTo("sales04");
        assertThat(detail.cancelledAt()).isEqualTo(java.time.LocalDateTime.of(2026, 11, 25, 10, 0));
        assertThat(detail.cancelReason()).isEqualTo("Duplicate request");
        verify(paymentCancellationAudit, never()).find(anyLong());
    }

    @Test
    void olderCancelledRowWithoutColumnsFallsBackToTheAuditRevision() {
        PaymentRequest request = request(PaymentRequestStatus.CANCELLED);
        when(paymentRequestRepository.findById(31L)).thenReturn(Optional.of(request));
        when(paymentCancellationAudit.find(31L))
                .thenReturn(Optional.of(new PaymentCancellationAudit.Cancellation(SALES_USER, "From audit")));
        when(userRepository.findById(SALES_USER)).thenReturn(Optional.of(sales));
        signIn("ACCOUNTANT");

        var detail = service.getRequest(31L);

        assertThat(detail.cancelReason()).isEqualTo("From audit");
        assertThat(detail.cancelledBy()).isEqualTo("sales04");
    }

    private PaymentRequest request(PaymentRequestStatus status) {
        return PaymentRequest.builder().id(31L).requestCode("PR-2611-001").dealer(dealer).createdBy(SALES_USER)
                .requestAmount(BigDecimal.valueOf(80)).transferContent("PR-2611-001").status(status).version(1).build();
    }

    private void signIn(String role) {
        var principal = UserPrincipal.builder().id(SALES_USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + role))).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
