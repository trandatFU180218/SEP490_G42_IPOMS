package vn.ipoms.service.finance.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentAllocationRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.finance.PaymentRequestSpecification;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.finance.PaymentRequestService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentRequestServiceImpl implements PaymentRequestService {

    private final PaymentRequestRepository paymentRequestRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final RxOrderRepository rxOrderRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final AttachmentRepository attachmentRepository;
    private final AuthEventRepository authEventRepository;
    private final CreditCalculationService creditCalculationService;
    private final ExcelExporter excelExporter;
    private final SystemParameterRepository systemParameterRepository;
    private final DealerRepository dealerRepository;

    @Override
    public PaymentRequestPageResponse getRequests(PaymentRequestFilter filter, Pageable pageable) {
        var page = PageResponse.from(paymentRequestRepository.findAll(
                PaymentRequestSpecification.from(filter), pageable), this::toResponse);
        PaymentRequestFilter summaryFilter = copyWithoutStatus(filter);
        var filtered = paymentRequestRepository.findAll(
                PaymentRequestSpecification.from(summaryFilter), Pageable.unpaged()).getContent();
        List<PaymentRequestPageResponse.Summary> summary = new ArrayList<>();
        for (PaymentRequestStatus status : PaymentRequestStatus.values()) {
            List<PaymentRequest> matching = filtered.stream()
                    .filter(payment -> payment.getStatus() == status).toList();
            BigDecimal amount = matching.stream().map(PaymentRequest::getRequestAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            summary.add(new PaymentRequestPageResponse.Summary(status, matching.size(), amount));
        }
        return PaymentRequestPageResponse.of(page, summary);
    }

    @Override
    public PaymentRequestResponse getRequest(Long id) {
        return toResponse(find(id));
    }

    @Override
    public PaymentAllocationPreview preview(Long id, BigDecimal actualAmount) {
        PaymentRequest payment = find(id);
        checkReconcilable(payment, null);
        if (actualAmount == null || actualAmount.signum() <= 0 || actualAmount.scale() > 0) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        CreditStatusResponse before = creditCalculationService.calculate(payment.getDealer().getId(), false);
        List<PaymentAllocationPreview.Row> rows = allocationRows(payment.getDealer().getId(), actualAmount);
        BigDecimal allocated = rows.stream().map(PaymentAllocationPreview.Row::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unallocated = actualAmount.subtract(allocated);
        BigDecimal afterDebt = before.currentDebt().subtract(actualAmount);
        BigDecimal afterUsed = afterDebt.add(before.openOrders());
        BigDecimal afterAvailable = before.creditLimit().subtract(afterUsed);
        long afterOverdue = overdueRemainingCount(payment.getDealer().getId(), actualAmount);
        var beforeSnapshot = snapshot(before.currentDebt(), before.creditUsed(), before.availableCredit(),
                before.overdueCount(), before.status());
        var afterSnapshot = snapshot(afterDebt, afterUsed, afterAvailable, afterOverdue,
                creditStatus(before.creditLimit(), afterUsed, afterOverdue));
        return PaymentAllocationPreview.builder().rows(rows).prepayment(unallocated)
                .before(beforeSnapshot).after(afterSnapshot).build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Auditable(action = AuditAction.CONFIRM, entity = "PaymentRequest", reasonArgument = 1)
    public PaymentRequestResponse confirm(Long id, ConfirmPaymentRequest input) {
        PaymentRequest payment = find(id);
        Long dealerId = payment.getDealer().getId();
        dealerRepository.findByIdForUpdate(dealerId).orElseThrow(ResourceNotFoundException::new);
        checkReconcilable(payment, input.getVersion());
        if (paymentRequestRepository.existsByBankRefIgnoreCaseAndStatusAndIdNot(
                input.getBankRef().trim(), PaymentRequestStatus.CONFIRMED, id)) {
            throw new DuplicateResourceException("bankRef", input.getBankRef().trim());
        }
        List<PaymentAllocationPreview.Row> plan = allocationRows(dealerId, input.getActualAmount());
        for (PaymentAllocationPreview.Row row : plan) {
            paymentAllocationRepository.save(PaymentAllocation.builder().paymentRequest(payment)
                    .rxOrder(rxOrderRepository.getReferenceById(row.orderId()))
                    .amount(row.amount()).build());
        }
        payment.setActualAmount(input.getActualAmount());
        payment.setReceivedDate(input.getReceivedDate());
        payment.setBankRef(input.getBankRef().trim());
        payment.setStatus(PaymentRequestStatus.CONFIRMED);
        payment.setDecidedAt(LocalDateTime.now());
        payment.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        payment.setRejectReason(null);
        paymentRequestRepository.saveAndFlush(payment);
        paymentAllocationRepository.flush();
        return toResponse(payment);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.REJECT, entity = "PaymentRequest", reasonArgument = 1)
    public PaymentRequestResponse reject(Long id, RejectPaymentRequest input) {
        PaymentRequest payment = find(id);
        checkReconcilable(payment, input.getVersion());
        payment.setStatus(PaymentRequestStatus.REJECTED);
        payment.setRejectReason(input.getReason().trim());
        payment.setDecidedAt(LocalDateTime.now());
        payment.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        return toResponse(paymentRequestRepository.saveAndFlush(payment));
    }

    @Override
    @Transactional
    public byte[] export(PaymentRequestFilter filter) {
        var page = paymentRequestRepository.findAll(PaymentRequestSpecification.from(filter), Pageable.unpaged());
        if (page.getTotalElements() > 10_000) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }
        List<List<Object>> rows = page.stream().map(p -> java.util.Arrays.<Object>asList(
                p.getRequestCode(), p.getDealer().getDealerCode(), p.getDealer().getName(),
                p.getRequestAmount(), p.getActualAmount(), p.getStatus(), p.getCreatedAt(),
                p.getReceivedDate(), p.getBankRef() == null ? "" : p.getBankRef(),
                p.getTransferContent(), p.getDecidedBy() == null ? "" : p.getDecidedBy().getUsername(),
                p.getDecidedAt(), p.getRejectReason())).toList();
        Long actorId = currentUserId();
        authEventRepository.save(AuthEvent.builder().userId(actorId)
                .eventType(AuthEventType.EXPORT)
                .detail("Payment request export; rows=" + rows.size()).build());
        List<List<Object>> totals = new ArrayList<>();
        for (PaymentRequestStatus status : PaymentRequestStatus.values()) {
            var matching = page.stream().filter(payment -> payment.getStatus() == status).toList();
            totals.add(List.of(status, matching.size(), matching.stream().map(PaymentRequest::getRequestAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)));
        }
        List<List<Object>> metadata = List.of(
                List.of("Exported by", SecurityUtils.getCurrentUsername().orElse(String.valueOf(actorId))),
                List.of("Exported at", LocalDateTime.now()),
                List.of("Rows", rows.size()));
        return excelExporter.export(List.of(
                new ExcelExporter.WorkbookSheet("Metadata",List.of("Field","Value"),metadata),
                new ExcelExporter.WorkbookSheet("Payments",List.of("Request code", "Dealer code", "Dealer",
                        "Requested amount", "Actual amount", "Status", "Created at", "Received date", "Bank ref",
                        "Transfer content", "Decided by", "Decided at", "Reason"), rows),
                new ExcelExporter.WorkbookSheet("Totals",List.of("Status","Count","Amount"),totals)));
    }

    private List<PaymentAllocationPreview.Row> allocationRows(Long dealerId, BigDecimal amount) {
        LocalDate today = LocalDate.now();
        List<OrderDebt> debts = orderDebts(dealerId);
        BigDecimal remainingPayment = amount;
        List<PaymentAllocationPreview.Row> rows = new ArrayList<>();
        for (OrderDebt debt : debts) {
            if (remainingPayment.signum() <= 0) break;
            BigDecimal allocated = remainingPayment.min(debt.owed());
            BigDecimal after = debt.owed().subtract(allocated);
            long overdueDays = debt.dueDate().isBefore(today)
                    ? ChronoUnit.DAYS.between(debt.dueDate(), today) : 0;
            rows.add(new PaymentAllocationPreview.Row(debt.order().getId(), debt.order().getOrderCode(),
                    debt.order().getDeliveredDate().toLocalDate(), debt.dueDate(), debt.owed(), allocated, after,
                    overdueDays));
            remainingPayment = remainingPayment.subtract(allocated);
        }
        return rows;
    }

    private List<OrderDebt> orderDebts(Long dealerId) {
        List<OrderDebt> debts = new ArrayList<>();
        int defaultTerm = intParameter("DEFAULT_PAYMENT_TERM_DAYS", 30);
        for (RxOrder order : rxOrderRepository
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscIdAsc(dealerId)) {
            BigDecimal allocated = paymentAllocationRepository.sumByOrderId(order.getId());
            BigDecimal owed = order.getTotalAmount().subtract(allocated).max(BigDecimal.ZERO);
            if (owed.signum() > 0) {
                int term = order.getPaymentTermDays() == null ? defaultTerm : order.getPaymentTermDays();
                debts.add(new OrderDebt(order, order.getDeliveredDate().toLocalDate().plusDays(term), owed));
            }
        }
        debts.sort(Comparator.comparing(OrderDebt::dueDate)
                .thenComparing(d -> d.order().getDeliveredDate()).thenComparing(d -> d.order().getId()));
        return debts;
    }

    private long overdueRemainingCount(Long dealerId, BigDecimal paymentAmount) {
        LocalDate today = LocalDate.now();
        BigDecimal remaining = paymentAmount;
        long overdue = 0;
        for (OrderDebt debt : orderDebts(dealerId)) {
            BigDecimal allocated = remaining.signum() > 0 ? remaining.min(debt.owed()) : BigDecimal.ZERO;
            BigDecimal owedAfter = debt.owed().subtract(allocated);
            remaining = remaining.subtract(allocated);
            if (debt.dueDate().isBefore(today) && owedAfter.signum() > 0) overdue++;
        }
        return overdue;
    }

    private PaymentRequestResponse toResponse(PaymentRequest payment) {
        List<PaymentRequestResponse.Allocation> allocations = paymentAllocationRepository
                .findByPaymentRequestIdOrderByIdAsc(payment.getId()).stream()
                .map(a -> new PaymentRequestResponse.Allocation(a.getRxOrder().getId(),
                        a.getRxOrder().getOrderCode(), a.getAmount())).toList();
        BigDecimal allocated = allocations.stream().map(PaymentRequestResponse.Allocation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unallocated = payment.getActualAmount() == null ? BigDecimal.ZERO
                : payment.getActualAmount().subtract(allocated).max(BigDecimal.ZERO);
        var creator = userRepository.findById(payment.getCreatedBy()).orElse(null);
        var sales = employeeRepository.findByUserId(payment.getCreatedBy()).orElse(null);
        String creatorName = creator == null ? String.valueOf(payment.getCreatedBy()) : creator.getUsername();
        List<PaymentRequestResponse.Evidence> evidences = evidence(payment);
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean canDecide = payment.getStatus() == PaymentRequestStatus.EVIDENCE_SUBMITTED
                && currentUserId != null && !currentUserId.equals(payment.getCreatedBy())
                && (payment.getEvidenceSubmittedBy() == null
                    || !currentUserId.equals(payment.getEvidenceSubmittedBy().getId()));
        return PaymentRequestResponse.builder().id(payment.getId()).requestCode(payment.getRequestCode())
                .dealerId(payment.getDealer().getId()).dealerCode(payment.getDealer().getDealerCode())
                .dealerName(payment.getDealer().getName()).amount(payment.getRequestAmount())
                .transferContent(payment.getTransferContent()).note(payment.getNote())
                .status(payment.getStatus()).dealerStatus(dealerStatus(payment.getStatus()))
                .salesName(sales == null ? creatorName : sales.getFullName())
                .salesPhone(sales == null ? null : sales.getPhone())
                .createdBy(creatorName).createdById(payment.getCreatedBy()).createdAt(payment.getCreatedAt())
                .debtAtCreation(payment.getDebtAtCreation()).evidenceSubmittedAt(payment.getEvidenceSubmittedAt())
                .confirmedAmount(payment.getActualAmount()).receivedDate(payment.getReceivedDate())
                .bankRef(payment.getBankRef())
                .confirmedBy(payment.getDecidedBy() == null ? null : payment.getDecidedBy().getUsername())
                .confirmedAt(payment.getStatus() == PaymentRequestStatus.CONFIRMED ? payment.getDecidedAt() : null)
                .rejectReason(payment.getRejectReason()).cancelledAt(payment.getCancelledAt())
                .canDecide(canDecide).evidences(evidences).allocations(allocations)
                .unallocated(unallocated).version(payment.getVersion()).build();
    }

    private List<PaymentRequestResponse.Evidence> evidence(PaymentRequest payment) {
        if (payment.getEvidenceSubmittedAt() == null) return List.of();
        List<PaymentRequestResponse.EvidenceFile> files = attachmentRepository
                .findByPaymentRequestId(payment.getId()).stream()
                .map(file -> new PaymentRequestResponse.EvidenceFile(file.getId(), file.getFileName(),
                        "application/pdf".equalsIgnoreCase(file.getMimeType()) ? "PDF" : "IMAGE",
                        file.getFileUrl()))
                .toList();
        boolean rejected = payment.getStatus() == PaymentRequestStatus.REJECTED;
        return List.of(new PaymentRequestResponse.Evidence(payment.getId(),
                payment.getEvidenceSubmittedBy() == null ? null
                        : payment.getEvidenceSubmittedBy().getUsername(),
                payment.getEvidenceSubmittedAt(),
                payment.getReceivedDate() == null ? payment.getEvidenceSubmittedAt().toLocalDate()
                        : payment.getReceivedDate(),
                payment.getBankRef(), payment.getNote(), files,
                rejected && payment.getDecidedBy() != null ? payment.getDecidedBy().getUsername() : null,
                rejected ? payment.getDecidedAt() : null,
                rejected ? payment.getRejectReason() : null));
    }

    private String dealerStatus(PaymentRequestStatus status) {
        return switch (status) {
            case EVIDENCE_SUBMITTED, REJECTED -> "UNDER_REVIEW";
            default -> status.name();
        };
    }

    private PaymentRequest find(Long id) {
        return paymentRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
    }

    private void checkReconcilable(PaymentRequest payment, Integer version) {
        if (version != null && !version.equals(payment.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
        if (payment.getStatus() != PaymentRequestStatus.EVIDENCE_SUBMITTED) {
            throw new AppException(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
        }
        Long current = currentUserId();
        if (current.equals(payment.getCreatedBy()) || (payment.getEvidenceSubmittedBy() != null
                && current.equals(payment.getEvidenceSubmittedBy().getId()))) {
            throw new AppException(ErrorCode.PAYMENT_SELF_DECISION);
        }
    }

    private PaymentAllocationPreview.CreditSnapshot snapshot(BigDecimal debt, BigDecimal used,
            BigDecimal available, long overdue, CreditStatusResponse.CreditStatus status) {
        return new PaymentAllocationPreview.CreditSnapshot(debt, used, available, overdue, status);
    }

    private CreditStatusResponse.CreditStatus creditStatus(BigDecimal limit, BigDecimal used, long overdue) {
        if (overdue > 0) return CreditStatusResponse.CreditStatus.OVERDUE;
        if (used.compareTo(limit) >= 0) return CreditStatusResponse.CreditStatus.OVER_LIMIT;
        BigDecimal warningPercent = decimalParameter("CREDIT_WARNING_PERCENT", BigDecimal.valueOf(80));
        if (used.compareTo(limit.multiply(warningPercent).movePointLeft(2)) >= 0) {
            return CreditStatusResponse.CreditStatus.NEAR_LIMIT;
        }
        return CreditStatusResponse.CreditStatus.NORMAL;
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    private int intParameter(String key, int fallback) {
        return systemParameterRepository.findByParamKey(key).map(parameter -> {
            try { return Integer.parseInt(parameter.getParamValue()); }
            catch (NumberFormatException ignored) { return fallback; }
        }).orElse(fallback);
    }

    private PaymentRequestFilter copyWithoutStatus(PaymentRequestFilter source) {
        PaymentRequestFilter copy = new PaymentRequestFilter();
        copy.setDealerId(source.getDealerId());
        copy.setSalesEmployeeId(source.getSalesEmployeeId());
        copy.setFromDate(source.getFromDate());
        copy.setToDate(source.getToDate());
        copy.setKeyword(source.getKeyword());
        return copy;
    }

    private BigDecimal decimalParameter(String key, BigDecimal fallback) {
        return systemParameterRepository.findByParamKey(key).map(parameter -> {
            try { return new BigDecimal(parameter.getParamValue()); }
            catch (NumberFormatException ignored) { return fallback; }
        }).orElse(fallback);
    }

    private record OrderDebt(RxOrder order, LocalDate dueDate, BigDecimal owed) { }
}
