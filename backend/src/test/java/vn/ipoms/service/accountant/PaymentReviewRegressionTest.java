package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.infrastructure.storage.FileStorageService;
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
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.finance.impl.PaymentRequestServiceImpl;

/** Regression tests of the Accountant payment review (UC-AC-08 to UC-AC-11). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentReviewRegressionTest {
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
    @Mock private FileStorageService fileStorageService;

    @InjectMocks private PaymentRequestServiceImpl service;

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private static void signIn(String role, long userId) {
        signIn(role, userId, null);
    }

    private static void signIn(String role, long userId, Long dealerId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(userId).dealerId(dealerId).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private static PaymentRequest submitted() {
        Dealer dealer = Dealer.builder().id(7L).dealerCode("41001").name("D").status(DealerStatus.ACTIVE).build();
        return PaymentRequest.builder().id(21L).requestCode("PR-1").dealer(dealer)
                .requestAmount(BigDecimal.valueOf(1_000_000)).status(PaymentRequestStatus.EVIDENCE_SUBMITTED)
                .createdBy(31L).evidenceSubmittedBy(User.builder().id(32L).username("sales2").build())
                .evidenceSubmittedAt(LocalDateTime.of(2026, 12, 1, 9, 0)).version(0).build();
    }

    private static Attachment receipt() {
        return Attachment.builder().id(41L).fileName("receipt.png").mimeType("image/png")
                .fileUrl("payment-evidence/21/receipt.png").build();
    }

    /** UC-AC-09: the Accountant reads the receipt through the API; the detail gives that path, not the storage path. */
    @Test
    void accountantDownloadsReceiptThroughTheApi() {
        signIn("ACCOUNTANT", 5L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));
        when(attachmentRepository.findByIdAndPaymentRequestId(41L, 21L)).thenReturn(Optional.of(receipt()));
        when(attachmentRepository.findByPaymentRequestId(21L)).thenReturn(List.of(receipt()));
        when(fileStorageService.load("payment-evidence/21/receipt.png"))
                .thenReturn(new ByteArrayResource(new byte[] {1}));

        var file = service.loadEvidence(21L, 41L);
        var detail = service.getRequest(21L);

        assertThat(file.mediaType()).isEqualTo("image/png");
        assertThat(file.name()).isEqualTo("receipt.png");
        assertThat(detail.evidences().get(0).files().get(0).url())
                .isEqualTo("/api/v1/payment-requests/21/evidence/41");
    }

    /** UC-AC-09 / GBR-SL-17: a Sales not assigned to the dealer cannot read its receipts (MSG-CM-24). */
    @Test
    void unassignedSalesCannotDownloadReceipt() {
        signIn("SALES", 9L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(7L, 9L))
                .thenReturn(false);

        assertThatThrownBy(() -> service.loadEvidence(21L, 41L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(fileStorageService, never()).load(any());
    }

    /** A file of another request is not served through this request. */
    @Test
    void fileOfAnotherRequestIsNotFound() {
        signIn("ACCOUNTANT", 5L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));
        when(attachmentRepository.findByIdAndPaymentRequestId(99L, 21L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadEvidence(21L, 99L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    /** UC-AC-08 / UC-AC-09: the Sales shown is the one who submitted the evidence, not the creator. */
    @Test
    void salesIsTheEvidenceSubmitter() {
        signIn("ACCOUNTANT", 5L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));
        when(employeeRepository.findByUserId(31L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().id(1L).fullName("Creator").build()));
        when(employeeRepository.findByUserId(32L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().id(2L).fullName("Submitter").build()));

        assertThat(service.getRequest(21L).salesName()).isEqualTo("Submitter");
    }

    /** GBR-AC-09: the creator may reconcile a request whose evidence someone else submitted. */
    @Test
    void creatorWhoDidNotSubmitTheEvidenceCanDecide() {
        signIn("ACCOUNTANT", 31L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));

        assertThat(service.getRequest(21L).canDecide()).isTrue();
    }

    /** UC-AC-10 Exc 6.1: the evidence submitter is refused (MSG-AC-28). */
    @Test
    void evidenceSubmitterCannotReject() {
        signIn("ACCOUNTANT", 32L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));
        var input = new vn.ipoms.dto.request.finance.RejectPaymentRequest();
        input.setVersion(0);
        input.setReason("Wrong amount");

        assertThatThrownBy(() -> service.reject(21L, input)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.PAYMENT_SELF_DECISION);
        assertThat(service.getRequest(21L).canDecide()).isFalse();
    }

    /** GBR-DE-09: dealer, branch and Director accounts cannot download a receipt (403), even of their own dealer. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"DEALER", "BRANCH", "DIRECTOR"})
    void onlySalesAndAccountantDownloadReceipts(String role) {
        signIn(role, 9L, "DIRECTOR".equals(role) ? null : 7L);
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(submitted()));

        assertThatThrownBy(() -> service.loadEvidence(21L, 41L)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(fileStorageService, never()).load(any());
    }

    /** GBR-DE-09: detail and list of a dealer account carry no evidence, reasons or internal note. */
    @Test
    @SuppressWarnings("unchecked")
    void dealerViewHidesEvidenceReasonsAndNote() {
        signIn("DEALER", 9L, 7L);
        PaymentRequest rejected = submitted();
        rejected.setStatus(PaymentRequestStatus.REJECTED);
        rejected.setRejectReason("Amount does not match");
        rejected.setNote("Call the owner first");
        PaymentRequest cancelled = submitted();
        cancelled.setId(22L);
        cancelled.setStatus(PaymentRequestStatus.CANCELLED);
        cancelled.setCancelReason("Duplicate");
        cancelled.setCancelledBy(User.builder().id(31L).username("sales1").build());
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(rejected));
        when(paymentRequestRepository.findById(22L)).thenReturn(Optional.of(cancelled));
        when(attachmentRepository.findByPaymentRequestId(any())).thenReturn(List.of(receipt()));
        when(paymentRequestRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(rejected, cancelled)));

        for (var response : List.of(service.getRequest(21L), service.getRequest(22L))) {
            assertThat(response.evidences()).isEmpty();
            assertThat(response.rejectReason()).isNull();
            assertThat(response.cancelReason()).isNull();
            assertThat(response.cancelledBy()).isNull();
            assertThat(response.note()).isNull();
        }
        var page = service.getRequests(new vn.ipoms.dto.request.finance.PaymentRequestFilter(),
                org.springframework.data.domain.PageRequest.of(0, 20));
        assertThat(page.content()).allSatisfy(row -> {
            assertThat(row.evidences()).isEmpty();
            assertThat(row.rejectReason()).isNull();
            assertThat(row.note()).isNull();
        });
    }

    /** The Accountant still reads the reasons and the note. */
    @Test
    void accountantStillReadsReasonsAndNote() {
        signIn("ACCOUNTANT", 5L);
        PaymentRequest rejected = submitted();
        rejected.setStatus(PaymentRequestStatus.REJECTED);
        rejected.setRejectReason("Amount does not match");
        rejected.setNote("Call the owner first");
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(rejected));

        var response = service.getRequest(21L);
        assertThat(response.rejectReason()).isEqualTo("Amount does not match");
        assertThat(response.note()).isEqualTo("Call the owner first");
        assertThat(response.evidences()).hasSize(1);
    }

    private static vn.ipoms.entity.order.RxOrder deliveredOrder(Long id, String code, long total, int daysAgo) {
        return vn.ipoms.entity.order.RxOrder.builder().id(id).orderCode(code).totalAmount(BigDecimal.valueOf(total))
                .deliveredDate(java.time.LocalDate.now().minusDays(daysAgo).atStartOfDay()).paymentTermDays(10)
                .orderStatus(vn.ipoms.entity.order.OrderStatus.builder().id(11L).code("SUCCESS_DELIVERY").build())
                .build();
    }

    private vn.ipoms.dto.response.finance.PaymentRequestResponse confirmWith(long actualAmount,
            List<vn.ipoms.entity.order.RxOrder> orders) {
        signIn("ACCOUNTANT", 5L);
        PaymentRequest payment = submitted();
        when(paymentRequestRepository.findById(21L)).thenReturn(Optional.of(payment));
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(payment.getDealer()));
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(orders);
        orders.forEach(order -> {
            when(rxOrderRepository.getReferenceById(order.getId())).thenReturn(order);
            when(paymentAllocationRepository.sumByOrderId(order.getId())).thenReturn(BigDecimal.ZERO);
        });
        when(creditCalculationService.releaseHeldOrders(7L)).thenReturn(List.of());
        var input = new vn.ipoms.dto.request.finance.ConfirmPaymentRequest();
        input.setActualAmount(BigDecimal.valueOf(actualAmount));
        input.setReceivedDate(java.time.LocalDate.now());
        input.setBankRef("REF-1");
        input.setVersion(0);
        return service.confirm(21L, input);
    }

    /** UC-AC-10 Alt 8.2: the overdue order the payment pays off is listed; the partly paid one is not. */
    @Test
    void confirmListsOverdueOrdersPaidOff() {
        var overdue = deliveredOrder(11L, "RX-OLD", 300_000, 40);
        var partly = deliveredOrder(12L, "RX-LATE", 500_000, 30);

        var result = confirmWith(500_000, List.of(overdue, partly));

        assertThat(result.overduePaidOrders()).singleElement().satisfies(row -> {
            assertThat(row.orderCode()).isEqualTo("RX-OLD");
            assertThat(row.amount()).isEqualByComparingTo("300000");
        });
    }

    /** UC-AC-10: no overdue order paid off (the only order is not due yet) gives an empty list. */
    @Test
    void confirmWithoutOverdueOrderListsNothing() {
        var notDue = deliveredOrder(11L, "RX-NEW", 300_000, 2);

        var result = confirmWith(300_000, List.of(notDue));

        assertThat(result.overduePaidOrders()).isEmpty();
    }
}
