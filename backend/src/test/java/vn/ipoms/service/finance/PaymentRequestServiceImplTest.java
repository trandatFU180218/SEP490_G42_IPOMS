package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.impl.PaymentRequestServiceImpl;

@ExtendWith(MockitoExtension.class)
class PaymentRequestServiceImplTest {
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

    @Test
    void createsTransferContentWithoutHyphensInDealerCode() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_SALES"));
        var principal = UserPrincipal.builder().id(5L).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));

        try {
            Dealer dealer = Dealer.builder().id(7L).dealerCode("DLR-HN-001")
                    .status(DealerStatus.ACTIVE).build();
            when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
            when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(7L, 5L))
                    .thenReturn(true);
            when(creditCalculationService.calculate(7L, false))
                    .thenReturn(CreditStatusResponse.builder().currentDebt(amount(1_000)).build());
            for (String key : List.of("FACTORY_BANK_NAME", "FACTORY_BANK_ACCOUNT_NO",
                    "FACTORY_BANK_ACCOUNT_NAME")) {
                when(systemParameterRepository.findByParamKey(key))
                        .thenReturn(Optional.of(SystemParameter.builder().paramValue("Configured").build()));
            }
            when(codeGeneratorService.nextCode(CodeType.PR)).thenReturn("PR-2611-001");
            when(paymentRequestRepository.save(any(PaymentRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            var result = service.createPaymentRequest(
                    new CreatePaymentRequest(7L, amount(500), null, false));

            assertThat(result.transferContent()).isEqualTo("PR2611001 DLRHN001");
            assertThat(dealer.getDealerCode()).isEqualTo("DLR-HN-001");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void listReturnsTotalsForEveryStatusIgnoringOnlyTheStatusFilter() {
        var filter = new vn.ipoms.dto.request.finance.PaymentRequestFilter();
        filter.setStatus(PaymentRequestStatus.EVIDENCE_SUBMITTED);
        PaymentRequest pending = PaymentRequest.builder().status(PaymentRequestStatus.EVIDENCE_SUBMITTED)
                .requestAmount(amount(200)).build();
        PaymentRequest confirmed = PaymentRequest.builder().status(PaymentRequestStatus.CONFIRMED)
                .requestAmount(amount(300)).build();
        when(paymentRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0))
                .thenReturn(new PageImpl<>(List.of(pending, confirmed)));

        var result = service.getRequests(filter, PageRequest.of(0, 20));

        assertThat(result.summary()).filteredOn(row -> row.status() == PaymentRequestStatus.EVIDENCE_SUBMITTED)
                .singleElement().satisfies(row -> {
                    assertThat(row.count()).isEqualTo(1);
                    assertThat(row.amount()).isEqualByComparingTo("200");
                });
        assertThat(result.summary()).filteredOn(row -> row.status() == PaymentRequestStatus.CONFIRMED)
                .singleElement().extracting(row -> row.amount()).isEqualTo(amount(300));
    }

    @Test
    void concurrentConfirmationsCannotAllocateMoreThanTheOrderDebt() throws Exception {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:payment_lock;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE dealer_lock (id BIGINT PRIMARY KEY)");
        jdbc.execute("INSERT INTO dealer_lock VALUES (7)");
        jdbc.execute("CREATE TABLE allocation (payment_id BIGINT PRIMARY KEY, amount DECIMAL(15,0))");
        var tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        var dealer = Dealer.builder().id(7L).build();
        var order = order(11L, "RX-11", 100, LocalDate.now().minusDays(1), 10);
        var first = payment(31L, dealer);
        var second = payment(32L, dealer);
        var bothReadPayment = new CountDownLatch(2);

        when(paymentRequestRepository.findById(any())).thenAnswer(call -> {
            bothReadPayment.countDown();
            if (!bothReadPayment.await(5, TimeUnit.SECONDS)) throw new AssertionError("Second confirmation did not start");
            return Optional.of(Long.valueOf(31).equals(call.getArgument(0)) ? first : second);
        });
        when(dealerRepository.findByIdForUpdate(7L)).thenAnswer(call -> {
            jdbc.queryForObject("SELECT id FROM dealer_lock WHERE id=7 FOR UPDATE", Long.class);
            return Optional.of(dealer);
        });
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(List.of(order));
        when(rxOrderRepository.getReferenceById(11L)).thenReturn(order);
        when(paymentAllocationRepository.sumByOrderId(11L)).thenAnswer(call ->
                jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM allocation", BigDecimal.class));
        when(paymentAllocationRepository.save(any())).thenAnswer(call -> {
            vn.ipoms.entity.finance.PaymentAllocation row = call.getArgument(0);
            jdbc.update("INSERT INTO allocation VALUES (?,?)", row.getPaymentRequest().getId(), row.getAmount());
            return row;
        });
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> confirm(tx, 31L));
            var two = executor.submit(() -> confirm(tx, 32L));
            one.get(10, TimeUnit.SECONDS);
            two.get(10, TimeUnit.SECONDS);
        }
        assertThat(jdbc.queryForList("SELECT amount FROM allocation ORDER BY amount", BigDecimal.class))
                .containsExactly(amount(20), amount(80));
        assertThat(first.getStatus()).isEqualTo(PaymentRequestStatus.CONFIRMED);
        assertThat(second.getStatus()).isEqualTo(PaymentRequestStatus.CONFIRMED);
    }

    private PaymentRequest payment(Long id, Dealer dealer) {
        return PaymentRequest.builder().id(id).dealer(dealer).createdBy(2L).version(1)
                .requestAmount(amount(80)).status(PaymentRequestStatus.EVIDENCE_SUBMITTED).build();
    }

    @Test
    void overpaymentConfirmsOnceAndKeepsTheUnallocatedAmount() {
        long paymentId = 31L;
        var dealer = Dealer.builder().id(7L).build();
        var order = order(11L, "RX-11", 20_000_000, LocalDate.now().minusDays(30), 10);
        var payment = payment(paymentId, dealer);
        var input = new vn.ipoms.dto.request.finance.ConfirmPaymentRequest();
        input.setActualAmount(amount(30_000_000));
        input.setReceivedDate(LocalDate.now());
        input.setBankRef("bank-ref");
        input.setVersion(1);
        when(paymentRequestRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(List.of(order));
        when(rxOrderRepository.getReferenceById(11L)).thenReturn(order);
        when(paymentAllocationRepository.sumByOrderId(11L)).thenReturn(BigDecimal.ZERO);
        var saved = new java.util.ArrayList<PaymentAllocation>();
        when(paymentAllocationRepository.save(any(PaymentAllocation.class))).thenAnswer(call -> {
            PaymentAllocation row = call.getArgument(0);
            saved.add(row);
            return row;
        });
        when(paymentAllocationRepository.findByPaymentRequestIdOrderByIdAsc(paymentId)).thenReturn(saved);
        when(creditCalculationService.releaseHeldOrders(7L))
                .thenReturn(List.of(RxOrder.builder().id(12L).orderCode("RX-HELD").build()));
        var principal = vn.ipoms.security.UserPrincipal.builder().id(5L).authorities(List.of()).build();
        var security = org.springframework.security.core.context.SecurityContextHolder.getContext();
        security.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                principal, null, List.of()));
        try {
            var result = service.confirm(paymentId, input);
            assertThat(result.status()).isEqualTo(PaymentRequestStatus.CONFIRMED);
            assertThat(result.confirmedAmount()).isEqualByComparingTo("30000000");
            assertThat(result.allocations()).singleElement()
                    .satisfies(row -> assertThat(row.amount()).isEqualByComparingTo("20000000"));
            assertThat(result.unallocated()).isEqualByComparingTo("10000000");
            assertThat(result.releasedOrderCodes()).containsExactly("RX-HELD");
            var sequence = org.mockito.Mockito.inOrder(paymentAllocationRepository, creditCalculationService);
            sequence.verify(paymentAllocationRepository).flush();
            sequence.verify(creditCalculationService).releaseHeldOrders(7L);
            assertThatThrownBy(() -> service.confirm(paymentId, input))
                    .isInstanceOfSatisfying(AppException.class, error ->
                            assertThat(error.getErrorCode()).isEqualTo(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED));
            verify(paymentAllocationRepository).save(any(PaymentAllocation.class));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportColumnsFollowUcAc11WithEvidenceSubmittedAt() {
        var dealer = Dealer.builder().id(7L).dealerCode("D007").name("Dealer").build();
        var submittedAt = LocalDate.of(2026, 11, 20).atTime(9, 15);
        var row = PaymentRequest.builder().id(31L).requestCode("PR-2611-001").dealer(dealer).createdBy(2L)
                .requestAmount(amount(80)).status(PaymentRequestStatus.EVIDENCE_SUBMITTED)
                .transferContent("PR-2611-001").evidenceSubmittedAt(submittedAt).build();
        var accountant = vn.ipoms.entity.account.User.builder().id(3L).username("acc01").build();
        var confirmed = PaymentRequest.builder().id(32L).requestCode("PR-2611-002").dealer(dealer).createdBy(2L)
                .requestAmount(amount(50)).status(PaymentRequestStatus.CONFIRMED)
                .transferContent("PR-2611-002").decidedBy(accountant).build();
        var noEmployee = vn.ipoms.entity.account.User.builder().id(4L).username("legacy-acc").build();
        var rejected = PaymentRequest.builder().id(33L).requestCode("PR-2611-003").dealer(dealer).createdBy(2L)
                .requestAmount(amount(20)).status(PaymentRequestStatus.REJECTED)
                .transferContent("PR-2611-003").decidedBy(noEmployee).build();
        when(paymentRequestRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(row, confirmed, rejected)));
        when(employeeRepository.findByUserId(2L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().fullName("Nguyen Sales").build()));
        when(employeeRepository.findByUserId(3L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().fullName("Tran Accountant").build()));
        when(employeeRepository.findByUserId(4L)).thenReturn(Optional.empty());
        var principal = vn.ipoms.security.UserPrincipal.builder().id(5L).authorities(List.of()).build();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(principal, null, List.of()));
        try {
            service.export(new vn.ipoms.dto.request.finance.PaymentRequestFilter());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        var sheets = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(excelExporter).export(sheets.capture());
        var payments = (ExcelExporter.WorkbookSheet) sheets.getValue().get(1);
        // UC-AC-11: Sales after the dealer name; requested and actual amounts kept; no "Created at".
        assertThat(payments.headers()).containsExactly("Request code", "Dealer code", "Dealer", "Sales",
                "Requested amount", "Actual amount", "Status", "Evidence submitted at", "Received date", "Bank ref",
                "Transfer content", "Decided by", "Decided at", "Reason");
        var values = payments.rows().get(0);
        assertThat(values.get(3)).isEqualTo("Nguyen Sales");
        assertThat(values.get(payments.headers().indexOf("Evidence submitted at"))).isEqualTo(submittedAt);
        // Decided by: employee full name like Sales; username only when the user has no employee; empty if undecided.
        int decidedBy = payments.headers().indexOf("Decided by");
        assertThat(values.get(decidedBy)).isEqualTo("");
        assertThat(payments.rows().get(1).get(decidedBy)).isEqualTo("Tran Accountant");
        assertThat(payments.rows().get(2).get(decidedBy)).isEqualTo("legacy-acc");
        // One employee lookup per user across both columns.
        verify(employeeRepository, org.mockito.Mockito.times(1)).findByUserId(2L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportWithNoMatchingRequestCreatesNoFile() {
        when(paymentRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThatThrownBy(() -> service.export(new vn.ipoms.dto.request.finance.PaymentRequestFilter()))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EXPORT_NO_DATA));
        org.mockito.Mockito.verifyNoInteractions(excelExporter, authEventRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportHeaderShowsTheFiltersAndAllocationsComeFromOneQuery() {
        var dealer = Dealer.builder().id(7L).dealerCode("D007").name("Dealer").build();
        var confirmed = PaymentRequest.builder().id(32L).requestCode("PR-2611-002").dealer(dealer)
                .requestAmount(amount(50)).status(PaymentRequestStatus.CONFIRMED).transferContent("PR2611002").build();
        var order = RxOrder.builder().id(100L).orderCode("RX-2611-0100").build();
        var allocatedAt = LocalDate.of(2026, 11, 21).atTime(10, 0);
        when(paymentRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(confirmed)));
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(
                vn.ipoms.entity.account.Employee.builder().fullName("Nguyen Sales").build()));
        when(paymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc(List.of(32L))).thenReturn(List.of(
                PaymentAllocation.builder().paymentRequest(confirmed).rxOrder(order).amount(amount(50))
                        .allocatedAt(allocatedAt).build()));
        var filter = new vn.ipoms.dto.request.finance.PaymentRequestFilter();
        filter.setKeyword(" PR-2611 ");
        filter.setDealerId(7L);
        filter.setSalesEmployeeId(11L);
        filter.setStatus(PaymentRequestStatus.CONFIRMED);
        filter.setFromDate(LocalDate.of(2026, 11, 1));

        withUser(5L, () -> service.export(filter));

        var sheets = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(excelExporter).export(sheets.capture());
        List<ExcelExporter.WorkbookSheet> workbook = sheets.getValue();
        assertThat(workbook).extracting(ExcelExporter.WorkbookSheet::name)
                .containsExactly("Metadata", "Payments", "Totals", "Allocations");
        assertThat(workbook.get(0).rows()).contains(
                List.of("Keyword", "PR-2611"), List.of("Dealer", "D007 - Dealer"), List.of("Sales", "Nguyen Sales"),
                List.of("Status", "CONFIRMED"), List.of("Evidence submitted from", LocalDate.of(2026, 11, 1)),
                List.of("Evidence submitted to", "All"));
        var allocations = workbook.get(3);
        assertThat(allocations.headers()).containsExactly("Request code", "Order code", "Amount", "Allocated at");
        assertThat(allocations.rows()).containsExactly(List.of("PR-2611-002", "RX-2611-0100", amount(50), allocatedAt));
        verify(paymentAllocationRepository, org.mockito.Mockito.times(1)).findByPaymentRequestIdInOrderByIdAsc(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportFileThatCannotBeCreatedGivesFileCreationError() {
        var dealer = Dealer.builder().id(7L).dealerCode("D007").name("Dealer").build();
        when(paymentRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(PaymentRequest.builder().id(31L).requestCode("PR-2611-001")
                        .dealer(dealer).requestAmount(amount(80)).status(PaymentRequestStatus.WAITING_EVIDENCE)
                        .transferContent("PR2611001").build())));
        when(excelExporter.export(any(List.class))).thenThrow(new AppException(ErrorCode.EXCEL_PROCESSING_ERROR));

        assertThatThrownBy(() -> withUser(5L, () -> service.export(new vn.ipoms.dto.request.finance.PaymentRequestFilter())))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EXPORT_FILE_CREATION_FAILED));
    }

    private static void withUser(Long userId, Runnable action) {
        var principal = UserPrincipal.builder().id(userId).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        try {
            action.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void confirm(TransactionTemplate tx, Long id) {
        var input = new vn.ipoms.dto.request.finance.ConfirmPaymentRequest();
        input.setActualAmount(amount(80));
        input.setReceivedDate(LocalDate.now());
        input.setBankRef("ref-" + id);
        input.setVersion(1);
        var principal = vn.ipoms.security.UserPrincipal.builder().id(5L).authorities(List.of()).build();
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        context.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                principal, null, List.of()));
        try {
            tx.executeWithoutResult(status -> service.confirm(id, input));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    void previewUsesDeliveryTimeEvenWhenDueDatesHaveOppositeOrder() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_ACCOUNTANT"));
        var accountant = UserPrincipal.builder().id(1L).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(accountant, null, authorities));
        try {
            previewAllocatesByDeliveryTime();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void previewAllocatesByDeliveryTime() {
        Dealer dealer = Dealer.builder().id(7L).creditLimit(amount(2_000)).build();
        PaymentRequest payment = PaymentRequest.builder().id(31L).dealer(dealer)
                .status(PaymentRequestStatus.EVIDENCE_SUBMITTED).createdBy(2L).version(1).build();
        RxOrder oldest = order(11L, "RX-11", 500, LocalDate.now().minusDays(30), 25);
        RxOrder newer = order(12L, "RX-12", 300, LocalDate.now().minusDays(20), 10);

        when(paymentRequestRepository.findById(31L)).thenReturn(Optional.of(payment));
        when(creditCalculationService.calculate(7L, false)).thenReturn(CreditStatusResponse.builder()
                .creditLimit(amount(2_000)).currentDebt(amount(700)).openOrders(amount(100))
                .creditUsed(amount(800)).availableCredit(amount(1_200)).overdueCount(2).prepayment(BigDecimal.ZERO)
                .status(CreditStatusResponse.CreditStatus.NORMAL).build());
        when(systemParameterRepository.findByParamKey("DEFAULT_PAYMENT_TERM_DAYS"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("10").build()));
        when(rxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(7L))
                .thenReturn(List.of(oldest, newer));
        when(paymentAllocationRepository.sumByOrderId(11L)).thenReturn(amount(100));
        when(paymentAllocationRepository.sumByOrderId(12L)).thenReturn(BigDecimal.ZERO);

        var result = service.preview(31L, amount(500));

        assertThat(result.rows()).extracting(row -> row.orderId()).containsExactly(11L, 12L);
        assertThat(result.rows()).extracting(row -> row.amount())
                .containsExactly(amount(400), amount(100));
        assertThat(result.rows().get(0).owedAfter()).isZero();
        assertThat(result.rows().get(1).owedAfter()).isEqualByComparingTo("200");
        assertThat(result.after().overdueCount()).isEqualTo(1);
        assertThat(result.prepayment()).isZero();

        var overpayment = service.preview(31L, amount(800));
        assertThat(overpayment.prepayment()).isEqualByComparingTo("100");
        assertThat(overpayment.after().currentDebt()).isZero();
        assertThat(overpayment.after().creditUsed()).isZero();
        assertThat(overpayment.after().overdueCount()).isZero();
    }

    private RxOrder order(Long id, String code, long total, LocalDate delivered, int term) {
        return RxOrder.builder().id(id).orderCode(code).totalAmount(amount(total))
                .deliveredDate(delivered.atStartOfDay()).paymentTermDays(term)
                .orderStatus(OrderStatus.builder().id(11L).code("SUCCESS_DELIVERY").name("Delivered").build())
                .build();
    }

    private BigDecimal amount(long value) {
        return BigDecimal.valueOf(value);
    }
}
