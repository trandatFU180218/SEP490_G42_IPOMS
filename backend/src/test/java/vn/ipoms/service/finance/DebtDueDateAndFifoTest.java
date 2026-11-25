package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.audit.PaymentCancellationAudit;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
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
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.impl.PaymentRequestServiceImpl;

/**
 * Report 3 GBR-AC-03 / GBR-AC-09 (UC-AC-10 step 8): due date = DATE(rx_order.delivered_date) + the order's frozen
 * payment term (default term when none); FIFO = earliest delivery time first, then lowest order code. The order
 * comes from the repository query (ORDER BY deliveredDate, orderCode, id) and is kept by the allocation.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebtDueDateAndFifoTest {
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

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void dueDateUsesTheDeliveryDayAndFifoKeepsDeliveryTimeThenOrderCode() {
        Dealer dealer = Dealer.builder().id(7L).build();
        PaymentRequest payment = PaymentRequest.builder().id(31L).dealer(dealer).createdBy(2L).version(1)
                .requestAmount(BigDecimal.valueOf(150)).status(PaymentRequestStatus.EVIDENCE_SUBMITTED).build();
        // Same delivery time: RX-001 before RX-002. Late evening still counts as that day for the due date.
        RxOrder first = order(11L, "RX-001", LocalDateTime.of(2026, 10, 1, 23, 30), 10);
        RxOrder second = order(12L, "RX-002", LocalDateTime.of(2026, 10, 1, 23, 30), null);
        RxOrder later = order(13L, "RX-000", LocalDateTime.of(2026, 10, 2, 8, 0), 5);
        when(paymentRequestRepository.findById(31L)).thenReturn(Optional.of(payment));
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(List.of(first, second, later));
        when(paymentAllocationRepository.sumByOrderId(anyLong())).thenReturn(BigDecimal.ZERO);
        when(systemParameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("20").build()));
        when(creditCalculationService.calculate(7L, false)).thenReturn(CreditStatusResponse.builder()
                .creditLimit(BigDecimal.valueOf(1_000)).currentDebt(BigDecimal.valueOf(300)).openOrders(BigDecimal.ZERO)
                .prepayment(BigDecimal.ZERO).creditUsed(BigDecimal.valueOf(300)).availableCredit(BigDecimal.valueOf(700))
                .overdueCount(0).build());
        signIn(5L);

        PaymentAllocationPreview preview = service.preview(31L, BigDecimal.valueOf(150));

        assertThat(preview.rows()).extracting(PaymentAllocationPreview.Row::orderCode)
                .containsExactly("RX-001", "RX-002");
        assertThat(preview.rows()).extracting(PaymentAllocationPreview.Row::deliveredDate)
                .containsOnly(LocalDate.of(2026, 10, 1));
        // Frozen term 10 → 11/10; no frozen term → default 20 → 21/10.
        assertThat(preview.rows()).extracting(PaymentAllocationPreview.Row::dueDate)
                .containsExactly(LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 21));
        assertThat(preview.rows()).extracting(PaymentAllocationPreview.Row::amount)
                .containsExactly(BigDecimal.valueOf(100), BigDecimal.valueOf(50));
        verify(rxOrderRepository).findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L);
    }

    private RxOrder order(Long id, String code, LocalDateTime delivered, Integer term) {
        return RxOrder.builder().id(id).orderCode(code).totalAmount(BigDecimal.valueOf(100))
                .deliveredDate(delivered).paymentTermDays(term)
                .orderStatus(OrderStatus.builder().id(10L).code("ON_DELIVERING").name("On delivering").build())
                .build();
    }

    private void signIn(Long userId) {
        var principal = vn.ipoms.security.UserPrincipal.builder().id(userId).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }
}
