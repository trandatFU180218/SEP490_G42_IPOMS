package vn.ipoms.service.finance.impl;

import vn.ipoms.dto.request.finance.CancelPaymentRequest;
import vn.ipoms.audit.PaymentCancellationAudit;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse.EvidenceFile;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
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
import vn.ipoms.repository.finance.PaymentRequestSpecification;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.util.DateTimeUtils;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentRequestServiceImpl implements PaymentRequestService {

    private static final String FACTORY_BANK_NAME = "FACTORY_BANK_NAME";
    private static final String FACTORY_BANK_ACCOUNT_NO = "FACTORY_BANK_ACCOUNT_NO";
    private static final String FACTORY_BANK_ACCOUNT_NAME = "FACTORY_BANK_ACCOUNT_NAME";

    private static final int MAX_EVIDENCE_FILES = 5;
    private static final java.util.Set<String> SORTABLE = java.util.Set.of(
            "requestCode", "dealer.name", "requestAmount", "transferContent", "evidenceSubmittedAt", "status",
            "createdAt");
    /** Media types accepted for a receipt (validateEvidenceFile); only these are served back. */
    private static final java.util.Set<String> EVIDENCE_MEDIA_TYPES = java.util.Set.of(
            "image/jpeg", "image/png", "application/pdf");
    private static final long MAX_EVIDENCE_FILE_SIZE = 5L * 1024 * 1024;
    /** GBR-AC-11: export limit of the payment request list. */
    private static final int MAX_EXPORT_ROWS = 10_000;
    private static final String ALL_FILTER = "All";

    private final PaymentCancellationAudit paymentCancellationAudit;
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

    private final SalesAssignmentRepository salesAssignmentRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentRequestCreatedResponse createPaymentRequest(CreatePaymentRequest request) {
        Long salesUserId = currentUserId();
        Dealer dealer = dealerRepository.findByIdForUpdate(request.dealerId())
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealer.getId(), salesUserId);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        BigDecimal currentDebt = creditCalculationService.calculate(dealer.getId(), false).currentDebt();
        if (request.amount().compareTo(currentDebt) > 0 && !request.confirmAboveDebt()) {
            throw new AppException(ErrorCode.AMOUNT_ABOVE_DEBT, currentDebt);
        }

        BankAccount bankAccount = findFactoryBankAccount()
                .orElseThrow(() -> new AppException(ErrorCode.BANK_ACCOUNT_NOT_SET));

        String requestCode = codeGeneratorService.nextCode(CodeType.PR);
        String transferDealerCode = dealer.getDealerCode().replaceAll("[^A-Za-z0-9]", "");
        String transferContent = requestCode.replace("-", "") + " " + transferDealerCode;

        PaymentRequest saved = paymentRequestRepository.save(PaymentRequest.builder()
                .requestCode(requestCode)
                .dealer(dealer)
                .requestAmount(request.amount())
                .transferContent(transferContent)
                .note(request.note() == null || request.note().isBlank()
                        ? null : request.note().strip())
                .status(PaymentRequestStatus.WAITING_EVIDENCE)
                .debtAtCreation(currentDebt)
                .createdBy(salesUserId)
                .build());

        return new PaymentRequestCreatedResponse(
                saved.getId(),
                saved.getRequestCode(),
                saved.getRequestAmount(),
                saved.getStatus(),
                saved.getTransferContent(),
                bankAccount);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentRequestDetailResponse submitEvidence(
            Long paymentRequestId, List<MultipartFile> files) {
        Long salesUserId = currentUserId();
        Long dealerId = paymentRequestRepository.findDealerIdByRequestId(paymentRequestId)
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealerId, salesUserId);
        dealerRepository.findByIdForUpdate(dealerId).orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealerId, salesUserId);

        PaymentRequest request = paymentRequestRepository.findByIdForUpdate(paymentRequestId)
                .orElseThrow(ResourceNotFoundException::new);

        PaymentRequestStatus status = request.getStatus();
        if (status != PaymentRequestStatus.WAITING_EVIDENCE
                && status != PaymentRequestStatus.REJECTED) {
            throw new AppException(ErrorCode.PAYMENT_EVIDENCE_NOT_ACCEPTED, request.getRequestCode(), status.name());
        }

        if (files == null || files.isEmpty()) {
            throw new AppException(ErrorCode.PAYMENT_EVIDENCE_REQUIRED, "files");
        }
        if (files.size() > MAX_EVIDENCE_FILES) {
            throw new AppException(ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
        }

        List<String> mediaTypes = files.stream().map(this::validateEvidenceFile).toList();
        var uploader = userRepository.getReferenceById(salesUserId);
        List<String> storedPaths = new ArrayList<>();
        registerEvidenceCleanup(storedPaths);

        for (int index = 0; index < files.size(); index++) {
            MultipartFile file = files.get(index);
            String path = fileStorageService.store(
                    file, "payment-evidence/" + paymentRequestId);
            storedPaths.add(path);

            attachmentRepository.save(Attachment.builder()
                    .paymentRequest(request)
                    .uploadedBy(uploader)
                    .fileUrl(path)
                    .fileName(file.getOriginalFilename())
                    .mimeType(mediaTypes.get(index))
                    .fileSize(Math.toIntExact(file.getSize()))
                    .build());
        }

        request.setEvidenceSubmittedBy(uploader);
        request.setEvidenceSubmittedAt(DateTimeUtils.now());
        request.setStatus(PaymentRequestStatus.EVIDENCE_SUBMITTED);

        return toSalesDetail(request);
    }

    private String validateEvidenceFile(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_EVIDENCE_FILE_SIZE) {
            throw new AppException(ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
        }

        String filename = file.getOriginalFilename();
        if (filename == null || filename.length() > 255
                || filename.contains("/") || filename.contains("\\")) {
            throw new AppException(ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
        }

        String lowerName = filename.toLowerCase(Locale.ROOT);
        try (var input = file.getInputStream()) {
            String header = HexFormat.of().formatHex(input.readNBytes(8));

            if ((lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"))
                    && header.startsWith("ffd8ff")) {
                return "image/jpeg";
            }
            if (lowerName.endsWith(".png") && header.startsWith("89504e470d0a1a0a")) {
                return "image/png";
            }
            if (lowerName.endsWith(".pdf") && header.startsWith("255044462d")) {
                return "application/pdf";
            }
        } catch (IOException exception) {
            throw new AppException(ErrorCode.FILE_STORAGE_ERROR, exception);
        }

        throw new AppException(ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
    }

    private void registerEvidenceCleanup(List<String> storedPaths) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_ROLLED_BACK) {
                            return;
                        }

                        for (String path : storedPaths) {
                            try {
                                fileStorageService.delete(path);
                            } catch (AppException exception) {
                                log.warn("Could not remove rolled-back payment evidence: {}",
                                        path, exception);
                            }
                        }
                    }
                });
    }

    private PaymentRequestDetailResponse toSalesDetail(PaymentRequest request) {
        Dealer dealer = request.getDealer();
        PaymentRequestStatus status = request.getStatus();
        boolean confirmed = status == PaymentRequestStatus.CONFIRMED;
        boolean rejected = status == PaymentRequestStatus.REJECTED;

        String createdBy = employeeRepository.findByUserId(request.getCreatedBy())
                .map(Employee::getFullName)
                .orElse(null);

        String decidedBy = null;
        if ((confirmed || rejected) && request.getDecidedBy() != null) {
            var decisionAccount = request.getDecidedBy();
            decidedBy = employeeRepository.findByUserId(decisionAccount.getId())
                    .map(Employee::getFullName)
                    .orElse(decisionAccount.getUsername());
        }

        List<EvidenceFile> evidenceFiles =
                attachmentRepository.findByPaymentRequestId(request.getId()).stream()
                        .map(file -> new EvidenceFile(
                                file.getId(), file.getFileName(), file.getMimeType(), file.getFileSize()))
                        .toList();

        return new PaymentRequestDetailResponse(
                request.getId(),
                request.getRequestCode(),
                dealer.getId(),
                dealer.getDealerCode(),
                dealer.getName(),
                request.getRequestAmount(),
                request.getDebtAtCreation(),
                request.getNote(),
                request.getTransferContent(),
                status,
                createdBy,
                request.getCreatedAt(),
                findFactoryBankAccount().orElse(null),
                request.getEvidenceSubmittedAt(),
                evidenceFiles,
                confirmed ? request.getActualAmount() : null,
                confirmed ? request.getReceivedDate() : null,
                confirmed ? decidedBy : null,
                confirmed ? request.getDecidedAt() : null,
                rejected ? decidedBy : null,
                rejected ? request.getDecidedAt() : null,
                rejected ? request.getRejectReason() : null,
                status == PaymentRequestStatus.CANCELLED ? request.getCancelledAt() : null,
                status == PaymentRequestStatus.CANCELLED && request.getCancelledBy() != null
                        ? employeeRepository.findByUserId(request.getCancelledBy().getId())
                                .map(Employee::getFullName).orElse(request.getCancelledBy().getUsername())
                        : null,
                status == PaymentRequestStatus.CANCELLED ? request.getCancelReason() : null);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BankAccount> findFactoryBankAccount() {
        String bankName = findBankSetting(FACTORY_BANK_NAME).orElse(null);
        String accountNumber = findBankSetting(FACTORY_BANK_ACCOUNT_NO).orElse(null);
        String accountHolder = findBankSetting(FACTORY_BANK_ACCOUNT_NAME).orElse(null);

        if (bankName == null || accountNumber == null || accountHolder == null) {
            return Optional.empty();
        }

        return Optional.of(new BankAccount(bankName, accountNumber, accountHolder));
    }

    private Optional<String> findBankSetting(String key) {
        return systemParameterRepository.findByParamKey(key)
                .map(parameter -> parameter.getParamValue().strip())
                .filter(value -> !value.isEmpty());
    }

    private void requireAssignedDealer(Long dealerId, Long salesUserId) {
        if (!SecurityUtils.hasRole("SALES")
                || !salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(
                        dealerId, salesUserId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentRequestResponse cancelPaymentRequest(Long id, CancelPaymentRequest input) {
        Long userId = currentUserId();
        Long dealerId = paymentRequestRepository.findDealerIdByRequestId(id)
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealerId, userId);
        dealerRepository.findByIdForUpdate(dealerId).orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealerId, userId);

        PaymentRequest request = paymentRequestRepository.findByIdForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (request.getStatus() != PaymentRequestStatus.WAITING_EVIDENCE
                && request.getStatus() != PaymentRequestStatus.REJECTED) {
            throw new AppException(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
        }
        String reason = input.reason().strip();
        // GBR-SL-22: who, when and why are kept on the request; the audit revision keeps the reason too.
        request.setCancelledAt(DateTimeUtils.now());
        request.setCancelledBy(userRepository.getReferenceById(userId));
        request.setCancelReason(reason);
        request.setStatus(PaymentRequestStatus.CANCELLED);
        paymentCancellationAudit.record(reason);
        return toResponse(paymentRequestRepository.saveAndFlush(request),
                new PaymentCancellationAudit.Cancellation(userId, reason));
    }

    @Override
    public PaymentRequestPageResponse getRequests(PaymentRequestFilter filter, Pageable pageable) {
        // UC-AC-08 (and the Sales / dealer lists): sortable columns of the Payment Request List.
        vn.ipoms.util.SortRules.allowOnly(pageable, SORTABLE);
        var page = PageResponse.from(paymentRequestRepository.findAll(
                visibleRequests(filter), pageable), this::toResponse);
        PaymentRequestFilter summaryFilter = copyWithoutStatus(filter);
        var filtered = paymentRequestRepository.findAll(
                visibleRequests(summaryFilter), Pageable.unpaged()).getContent();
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
        PaymentRequest request = findVisible(id);
        PaymentCancellationAudit.Cancellation cancellation =
                !isDealerAccount() && request.getStatus() == PaymentRequestStatus.CANCELLED
                        ? storedCancellation(request)
                        : null;
        return toResponse(request, cancellation, findFactoryBankAccount().orElse(null));
    }

    @Override
    public EvidenceContent loadEvidence(Long id, Long fileId) {
        // GBR-DE-09: receipts are handled between the Sales and Accounting only; dealer, branch and Director accounts
        // are refused (403). A Sales reads the requests of the dealers currently assigned (404 otherwise, MSG-CM-24).
        if (!SecurityUtils.hasRole("ACCOUNTANT") && !SecurityUtils.hasRole("SALES")) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        PaymentRequest request = findVisible(id);
        var file = attachmentRepository.findByIdAndPaymentRequestId(fileId, request.getId())
                .orElseThrow(ResourceNotFoundException::new);
        String mediaType = file.getMimeType();
        if (mediaType == null || !EVIDENCE_MEDIA_TYPES.contains(mediaType.toLowerCase(Locale.ROOT))) {
            throw new ResourceNotFoundException();
        }
        return new EvidenceContent(fileStorageService.load(file.getFileUrl()), file.getFileName(), mediaType);
    }

    /** The request when the caller may open it (UC-AC-09, GBR-SL-17); outside the scope it does not exist (MSG-CM-24). */
    private PaymentRequest findVisible(Long id) {
        PaymentRequest request = find(id);
        Long dealerId = request.getDealer().getId();
        if (SecurityUtils.hasRole("SALES")
                && !salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(
                        dealerId, currentUserId())) {
            throw new ResourceNotFoundException();
        }
        if (isDealerAccount()
                && SecurityUtils.getCurrentDealerScope().filter(dealerId::equals).isEmpty()) {
            throw new ResourceNotFoundException();
        }
        return request;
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
        BigDecimal afterDebt = before.currentDebt().subtract(allocated).max(BigDecimal.ZERO);
        BigDecimal afterUsed = afterDebt.add(before.openOrders())
                .subtract(before.prepayment()).subtract(unallocated).max(BigDecimal.ZERO);
        BigDecimal afterAvailable = before.creditLimit().subtract(afterUsed);
        long paidOverdue = rows.stream().filter(row -> row.overdueDays() > 0 && row.owedAfter().signum() == 0).count();
        long afterOverdue = Math.max(0, before.overdueCount() - paidOverdue);
        var beforeSnapshot = snapshot(before.currentDebt(), before.creditUsed(), before.availableCredit(),
                before.overdueCount(), before.status());
        var afterSnapshot = snapshot(afterDebt, afterUsed, afterAvailable, afterOverdue,
                CreditStatusResponse.CreditStatus.fromAmounts(before.creditLimit(), afterUsed,
                        decimalParameter("CREDIT_WARNING_PERCENT", BigDecimal.valueOf(80))));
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
        payment.setDecidedAt(DateTimeUtils.now());
        payment.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        payment.setRejectReason(null);
        paymentRequestRepository.saveAndFlush(payment);
        paymentAllocationRepository.flush();
        // GBR-AC-16: the lower debt may bring held orders back within the limit (same transaction).
        List<String> releasedOrderCodes = creditCalculationService.releaseHeldOrders(dealerId).stream()
                .map(RxOrder::getOrderCode).toList();
        // UC-AC-10 Alt 8.2: overdue orders whose balance this payment brings to 0 lose their overdue warning.
        List<PaymentRequestResponse.Allocation> overduePaid = plan.stream()
                .filter(row -> row.overdueDays() > 0 && row.owedAfter().signum() == 0)
                .map(row -> new PaymentRequestResponse.Allocation(row.orderId(), row.orderCode(), row.amount()))
                .toList();
        return toResponse(payment).toBuilder().releasedOrderCodes(releasedOrderCodes)
                .overduePaidOrders(overduePaid).build();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.REJECT, entity = "PaymentRequest", reasonArgument = 1)
    public PaymentRequestResponse reject(Long id, RejectPaymentRequest input) {
        PaymentRequest payment = find(id);
        checkReconcilable(payment, input.getVersion());
        payment.setStatus(PaymentRequestStatus.REJECTED);
        payment.setRejectReason(input.getReason().trim());
        payment.setDecidedAt(DateTimeUtils.now());
        payment.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        return toResponse(paymentRequestRepository.saveAndFlush(payment));
    }

    @Override
    @Transactional
    public byte[] export(PaymentRequestFilter filter) {
        var page = paymentRequestRepository.findAll(visibleRequests(filter), Pageable.unpaged());
        // UC-AC-11 Step 3.1 / 3.2: no file when nothing matches (MSG-AC-30) or above the limit (MSG-AC-31).
        if (page.isEmpty()) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }
        if (page.getTotalElements() > MAX_EXPORT_ROWS) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }
        // UC-AC-11: Sales = the Sales who submitted the evidence (UC-AC-08); Decided by = the Accountant who decided.
        // Both show the employee full name (one lookup per user); a decider without employee shows the username.
        java.util.Map<Long, java.util.Optional<String>> fullNames = new java.util.HashMap<>();
        java.util.function.Function<Long, java.util.Optional<String>> fullName = userId -> fullNames.computeIfAbsent(
                userId, id -> employeeRepository.findByUserId(id).map(Employee::getFullName));
        List<List<Object>> rows = page.stream().map(p -> java.util.Arrays.<Object>asList(
                p.getRequestCode(), p.getDealer().getDealerCode(), p.getDealer().getName(),
                salesUserId(p) == null ? "" : fullName.apply(salesUserId(p)).orElse(""),
                p.getRequestAmount(), p.getActualAmount(), p.getStatus(),
                p.getEvidenceSubmittedAt(), p.getReceivedDate(), p.getBankRef() == null ? "" : p.getBankRef(),
                p.getTransferContent(),
                p.getDecidedBy() == null ? ""
                        : fullName.apply(p.getDecidedBy().getId()).orElse(p.getDecidedBy().getUsername()),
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
        List<List<Object>> metadata = new ArrayList<>(List.of(
                List.of("Exported by", SecurityUtils.getCurrentUsername().orElse(String.valueOf(actorId))),
                List.of("Exported at", DateTimeUtils.now()),
                List.of("Rows", rows.size())));
        metadata.addAll(exportFilterRows(filter));
        // UC-AC-11 "Allocations (order code, amount)": one query for every exported request (no N+1).
        List<Long> requestIds = page.stream().map(PaymentRequest::getId).toList();
        List<List<Object>> allocations = paymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc(requestIds)
                .stream()
                .map(allocation -> List.<Object>of(allocation.getPaymentRequest().getRequestCode(),
                        allocation.getRxOrder().getOrderCode(), allocation.getAmount(), allocation.getAllocatedAt()))
                .toList();
        List<ExcelExporter.WorkbookSheet> sheets = List.of(
                new ExcelExporter.WorkbookSheet("Metadata", List.of("Field", "Value"), metadata),
                new ExcelExporter.WorkbookSheet("Payments", List.of("Request code", "Dealer code", "Dealer", "Sales",
                        "Requested amount", "Actual amount", "Status", "Evidence submitted at", "Received date", "Bank ref",
                        "Transfer content", "Decided by", "Decided at", "Reason"), rows),
                new ExcelExporter.WorkbookSheet("Totals", List.of("Status", "Count", "Amount"), totals),
                new ExcelExporter.WorkbookSheet("Allocations",
                        List.of("Request code", "Order code", "Amount", "Allocated at"), allocations));
        try {
            return excelExporter.export(sheets);
        } catch (RuntimeException exception) {
            // UC-AC-11 Step 4.1: the file cannot be created (MSG-AC-32); the audit event rolls back with it.
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED, exception);
        }
    }

    /** UC-AC-11 header "the filters used": keyword, dealer, Sales, status and evidence date range ("All" when not set). */
    private List<List<Object>> exportFilterRows(PaymentRequestFilter filter) {
        String dealer = filter.getDealerId() == null ? ALL_FILTER
                : dealerRepository.findById(filter.getDealerId())
                        .map(found -> found.getDealerCode() + " - " + found.getName())
                        .orElse(String.valueOf(filter.getDealerId()));
        String sales = filter.getSalesEmployeeId() == null ? ALL_FILTER
                : employeeRepository.findById(filter.getSalesEmployeeId())
                        .map(Employee::getFullName)
                        .orElse(String.valueOf(filter.getSalesEmployeeId()));
        String keyword = filter.getKeyword() == null || filter.getKeyword().isBlank() ? ALL_FILTER : filter.getKeyword().strip();
        return List.of(
                List.of("Keyword", keyword),
                List.of("Dealer", dealer),
                List.of("Sales", sales),
                List.of("Status", filter.getStatus() == null ? ALL_FILTER : filter.getStatus().name()),
                List.of("Evidence submitted from", filter.getFromDate() == null ? ALL_FILTER : filter.getFromDate()),
                List.of("Evidence submitted to", filter.getToDate() == null ? ALL_FILTER : filter.getToDate()));
    }

    private List<PaymentAllocationPreview.Row> allocationRows(Long dealerId, BigDecimal amount) {
        LocalDate today = DateTimeUtils.today();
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
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(dealerId)) {
            BigDecimal allocated = paymentAllocationRepository.sumByOrderId(order.getId());
            BigDecimal owed = order.getTotalAmount().subtract(allocated).max(BigDecimal.ZERO);
            if (owed.signum() > 0) {
                int term = order.getPaymentTermDays() == null ? defaultTerm : order.getPaymentTermDays();
                debts.add(new OrderDebt(order, order.getDeliveredDate().toLocalDate().plusDays(term), owed));
            }
        }
        return debts;
    }

    private PaymentRequestResponse toResponse(PaymentRequest payment) {
        return toResponse(payment, null);
    }

    /** Canceller and reason from the request columns (GBR-SL-22); the audit revision only for rows without them. */
    private PaymentCancellationAudit.Cancellation storedCancellation(PaymentRequest request) {
        if (request.getCancelReason() == null) {
            return paymentCancellationAudit.find(request.getId()).orElse(null);
        }
        return new PaymentCancellationAudit.Cancellation(
                request.getCancelledBy() == null ? null : request.getCancelledBy().getId(), request.getCancelReason());
    }

    private PaymentRequestResponse toResponse(
            PaymentRequest payment, PaymentCancellationAudit.Cancellation cancellation) {
        return toResponse(payment, cancellation, null);
    }

    private PaymentRequestResponse toResponse(
            PaymentRequest payment,
            PaymentCancellationAudit.Cancellation cancellation,
            BankAccount bankAccount) {
        List<PaymentRequestResponse.Allocation> allocations = paymentAllocationRepository
                .findByPaymentRequestIdOrderByIdAsc(payment.getId()).stream()
                .map(a -> new PaymentRequestResponse.Allocation(a.getRxOrder().getId(),
                        a.getRxOrder().getOrderCode(), a.getAmount())).toList();
        BigDecimal allocated = allocations.stream().map(PaymentRequestResponse.Allocation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unallocated = payment.getActualAmount() == null ? BigDecimal.ZERO
                : payment.getActualAmount().subtract(allocated).max(BigDecimal.ZERO);
        var creator = userRepository.findById(payment.getCreatedBy()).orElse(null);
        var sales = employeeRepository.findByUserId(salesUserId(payment)).orElse(null);
        String creatorName = creator == null ? String.valueOf(payment.getCreatedBy()) : creator.getUsername();
        // GBR-DE-09: a dealer / branch account never receives evidence files, rejection or cancellation reasons, the
        // canceller, nor the internal note; it follows the result through dealerStatus.
        boolean dealerView = isDealerAccount();
        List<PaymentRequestResponse.Evidence> evidences = dealerView ? List.of() : evidence(payment);
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean canDecide = payment.getStatus() == PaymentRequestStatus.EVIDENCE_SUBMITTED
                && currentUserId != null && !isEvidenceSubmitter(payment, currentUserId);
        return PaymentRequestResponse.builder().id(payment.getId()).requestCode(payment.getRequestCode())
                .dealerId(payment.getDealer().getId()).dealerCode(payment.getDealer().getDealerCode())
                .dealerName(payment.getDealer().getName()).amount(payment.getRequestAmount())
                .transferContent(payment.getTransferContent()).note(dealerView ? null : payment.getNote())
                .bankAccount(bankAccount)
                .status(payment.getStatus()).dealerStatus(dealerStatus(payment.getStatus()))
                .salesName(sales == null ? creatorName : sales.getFullName())
                .salesPhone(sales == null ? null : sales.getPhone())
                .createdBy(creatorName).createdById(payment.getCreatedBy()).createdAt(payment.getCreatedAt())
                .debtAtCreation(payment.getDebtAtCreation()).evidenceSubmittedAt(payment.getEvidenceSubmittedAt())
                .confirmedAmount(payment.getActualAmount()).receivedDate(payment.getReceivedDate())
                .bankRef(payment.getBankRef())
                .confirmedBy(payment.getDecidedBy() == null ? null : payment.getDecidedBy().getUsername())
                .confirmedAt(payment.getStatus() == PaymentRequestStatus.CONFIRMED ? payment.getDecidedAt() : null)
                .rejectReason(dealerView ? null : payment.getRejectReason()).cancelledAt(payment.getCancelledAt())
                .cancelledBy(dealerView || cancellation == null || cancellation.userId() == null ? null
                        : userRepository.findById(cancellation.userId()).map(user -> user.getUsername()).orElse(null))
                .cancelReason(dealerView || cancellation == null ? null : cancellation.reason())
                .canDecide(canDecide).evidences(evidences).allocations(allocations)
                .unallocated(unallocated).version(payment.getVersion()).build();
    }

    private List<PaymentRequestResponse.Evidence> evidence(PaymentRequest payment) {
        if (payment.getEvidenceSubmittedAt() == null) return List.of();
        List<PaymentRequestResponse.EvidenceFile> files = attachmentRepository
                .findByPaymentRequestId(payment.getId()).stream()
                .map(file -> new PaymentRequestResponse.EvidenceFile(file.getId(), file.getFileName(),
                        "application/pdf".equalsIgnoreCase(file.getMimeType()) ? "PDF" : "IMAGE",
                        evidenceUrl(payment.getId(), file.getId())))
                .toList();
        boolean rejected = payment.getStatus() == PaymentRequestStatus.REJECTED;
        return List.of(new PaymentRequestResponse.Evidence(payment.getId(),
                payment.getEvidenceSubmittedBy() == null ? null
                        : payment.getEvidenceSubmittedBy().getUsername(),
                payment.getEvidenceSubmittedAt(),
                payment.getTransferDate(),
                payment.getBankRef(), payment.getNote(), files,
                rejected && payment.getDecidedBy() != null ? payment.getDecidedBy().getUsername() : null,
                rejected ? payment.getDecidedAt() : null,
                rejected ? payment.getRejectReason() : null));
    }

    /**
     * Sales of a payment request in the lists and the export (UC-AC-08, UC-AC-11): the user who submitted the evidence,
     * or the creator while no evidence has been submitted. Same person as the salesEmployeeId filter.
     */
    private static Long salesUserId(PaymentRequest payment) {
        return payment.getEvidenceSubmittedBy() != null ? payment.getEvidenceSubmittedBy().getId() : payment.getCreatedBy();
    }

    /** Download path of a receipt; the storage path on the server is never sent (UC-AC-09). */
    private static String evidenceUrl(Long requestId, Long fileId) {
        return vn.ipoms.util.AppConstants.API_V1 + "/payment-requests/" + requestId + "/evidence/" + fileId;
    }

    private String dealerStatus(PaymentRequestStatus status) {
        return switch (status) {
            case EVIDENCE_SUBMITTED, REJECTED -> "UNDER_REVIEW";
            default -> status.name();
        };
    }

    private Specification<PaymentRequest> visibleRequests(PaymentRequestFilter filter) {
        boolean sales = SecurityUtils.hasRole("SALES");
        Specification<PaymentRequest> specification = PaymentRequestSpecification.from(filter, sales);
        if (sales) {
            return specification.and(PaymentRequestSpecification.assignedToSalesUser(currentUserId()));
        }
        if (isDealerAccount()) {
            Long dealerId = SecurityUtils.getCurrentDealerScope()
                    .orElseThrow(ResourceNotFoundException::new);
            return specification.and((root, query, cb) -> cb.equal(root.get("dealer").get("id"), dealerId));
        }
        return specification;
    }

    private boolean isDealerAccount() {
        return SecurityUtils.hasRole("DEALER") || SecurityUtils.hasRole("BRANCH");
    }

    private PaymentRequest find(Long id) {
        return paymentRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
    }

    private void checkReconcilable(PaymentRequest payment, Integer version) {
        if (version != null && !version.equals(payment.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
        if (payment.getStatus() != PaymentRequestStatus.EVIDENCE_SUBMITTED) {
            throw new AppException(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
        }
        // GBR-AC-09 / UC-AC-10 Exc 6.1: only the person who submitted the evidence cannot decide it (MSG-AC-28).
        if (isEvidenceSubmitter(payment, currentUserId())) {
            throw new AppException(ErrorCode.PAYMENT_SELF_DECISION);
        }
    }

    private static boolean isEvidenceSubmitter(PaymentRequest payment, Long userId) {
        return payment.getEvidenceSubmittedBy() != null && userId.equals(payment.getEvidenceSubmittedBy().getId());
    }

    private PaymentAllocationPreview.CreditSnapshot snapshot(BigDecimal debt, BigDecimal used,
            BigDecimal available, long overdue, CreditStatusResponse.CreditStatus status) {
        return new PaymentAllocationPreview.CreditSnapshot(debt, used, available, overdue, status);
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
