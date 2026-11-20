package vn.ipoms.service.finance.impl;

import java.io.IOException;
import java.math.BigDecimal;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse.EvidenceFile;
import vn.ipoms.dto.response.finance.PaymentRequestListItemResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse.StatusSummary;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;
import vn.ipoms.repository.finance.PaymentRequestSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.DateTimeUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentRequestServiceImpl implements PaymentRequestService {

    private static final String FACTORY_BANK_NAME = "FACTORY_BANK_NAME";
    private static final String FACTORY_BANK_ACCOUNT_NO = "FACTORY_BANK_ACCOUNT_NO";
    private static final String FACTORY_BANK_ACCOUNT_NAME = "FACTORY_BANK_ACCOUNT_NAME";

    private static final int MAX_EVIDENCE_FILES = 5;
    private static final long MAX_EVIDENCE_FILE_SIZE = 5L * 1024 * 1024;

    private final PaymentRequestRepository paymentRequestRepository;
    private final DealerService dealerService;
    private final RxOrderService rxOrderService;
    private final SystemParameterService systemParameterService;
    private final CodeGeneratorService codeGeneratorService;
    private final EmployeeRepository employeeRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public PaymentRequestCreatedResponse createPaymentRequest(CreatePaymentRequest request) {
        Long salesUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        Dealer dealer = dealerService.requireActiveAssignedDealerForUpdate(request.dealerId());

        BigDecimal currentDebt = rxOrderService.getCurrentDealerDebt(dealer.getId());
        if (request.amount().compareTo(currentDebt) > 0 && !request.confirmAboveDebt()) {
            throw new AppException(ErrorCode.AMOUNT_ABOVE_DEBT, currentDebt);
        }

        BankAccount bankAccount = findFactoryBankAccount()
                .orElseThrow(() -> new AppException(ErrorCode.BANK_ACCOUNT_NOT_SET));

        String requestCode = codeGeneratorService.nextCode(CodeType.PR);
        String transferContent = requestCode.replace("-", "") + " " + dealer.getDealerCode();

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
    @Transactional(readOnly = true)
    public PaymentRequestPageResponse listForSales(
            PaymentRequestFilter filter, Pageable pageable) {
        Long salesUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        Specification<PaymentRequest> specification =
                PaymentRequestSpecification.forSales(salesUserId, filter);

        PageResponse<PaymentRequestListItemResponse> page = PageResponse.from(
                paymentRequestRepository.findAll(specification, pageable),
                this::toListItem);

        List<StatusSummary> summary = paymentRequestRepository.summarize(specification)
                .stream()
                .map(totals -> new StatusSummary(totals.status(), totals.count(), totals.amount()))
                .toList();

        return new PaymentRequestPageResponse(page, summary);
    }

    private PaymentRequestListItemResponse toListItem(PaymentRequest request) {
        Dealer dealer = request.getDealer();
        PaymentRequestStatus status = request.getStatus();
        BigDecimal confirmedAmount = status == PaymentRequestStatus.CONFIRMED
                ? request.getActualAmount()
                : null;

        return new PaymentRequestListItemResponse(
                request.getId(),
                request.getRequestCode(),
                dealer.getDealerCode(),
                dealer.getName(),
                request.getRequestAmount(),
                request.getCreatedAt(),
                status,
                request.getEvidenceSubmittedAt(),
                confirmedAmount);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentRequestDetailResponse getDetailForSales(Long paymentRequestId) {
        Long salesUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        Specification<PaymentRequest> specification =
                PaymentRequestSpecification.forSales(salesUserId, new PaymentRequestFilter())
                        .and((root, query, builder) -> builder.equal(root.get("id"), paymentRequestId));

        PaymentRequest request = paymentRequestRepository.findOne(specification)
                .orElseThrow(ResourceNotFoundException::new);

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
                attachmentRepository.findByPaymentRequestId(paymentRequestId).stream()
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
                status == PaymentRequestStatus.CANCELLED ? request.getCancelledAt() : null);
    }

    @Override
    @Transactional
    public PaymentRequestDetailResponse submitEvidence(
            Long paymentRequestId, List<MultipartFile> files) {
        Long salesUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        PaymentRequest request = paymentRequestRepository.findByIdForUpdate(paymentRequestId)
                .orElseThrow(ResourceNotFoundException::new);

        try {
            dealerService.requireAssignedDealer(request.getDealer().getId());
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        PaymentRequestStatus status = request.getStatus();
        if (status != PaymentRequestStatus.WAITING_EVIDENCE
                && status != PaymentRequestStatus.REJECTED) {
            throw new AppException(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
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

        return getDetailForSales(paymentRequestId);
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

    @Override
    @Transactional(readOnly = true)
    public Optional<BankAccount> findFactoryBankAccount() {
        String bankName = systemParameterService.findText(FACTORY_BANK_NAME).orElse(null);
        String accountNumber = systemParameterService.findText(FACTORY_BANK_ACCOUNT_NO).orElse(null);
        String accountHolder = systemParameterService.findText(FACTORY_BANK_ACCOUNT_NAME).orElse(null);

        if (bankName == null || accountNumber == null || accountHolder == null) {
            return Optional.empty();
        }

        return Optional.of(new BankAccount(bankName, accountNumber, accountHolder));
    }
}
