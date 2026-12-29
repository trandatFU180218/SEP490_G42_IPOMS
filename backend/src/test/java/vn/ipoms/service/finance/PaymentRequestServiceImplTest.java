package vn.ipoms.service.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import vn.ipoms.audit.PaymentCancellationAudit;
import vn.ipoms.dto.request.finance.CancelPaymentRequest;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview.Row;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse.BankAccount;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse.EvidenceFile;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse.Summary;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentAllocation;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.infrastructure.excel.ExcelExporter.WorkbookSheet;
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
import vn.ipoms.service.finance.impl.PaymentRequestServiceImpl;
import vn.ipoms.util.DateTimeUtils;

/** Unit tests of PaymentRequestServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class PaymentRequestServiceImplTest {

    private static final Long DEALER_ID = 1L;
    private static final Long REQUEST_ID = 50L;
    private static final Long FILE_ID = 7L;
    private static final Long SALES_ID = 10L;
    private static final Long ACCOUNTANT_ID = 20L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 10, 0);
    private static final LocalDateTime SUBMITTED_AT = LocalDateTime.of(2026, 11, 15, 9, 0);
    private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);
    private static final int FIVE_MB = 5 * 1024 * 1024;
    private static final String JPG = "ffd8ffe000104a46";
    private static final String PNG = "89504e470d0a1a0a";
    private static final String PDF = "255044462d312e34";
    private static final String TEXT = "68656c6c6f20796f";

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
    @Mock private PaymentCancellationAudit paymentCancellationAudit;

    @InjectMocks private PaymentRequestServiceImpl service;

    private Dealer dealer;
    private List<RxOrder> orders;
    private MockedStatic<DateTimeUtils> clock;

    @BeforeEach
    void setUp() {
        dealer = Dealer.builder().id(DEALER_ID).dealerCode("41001").name("Sao Mai Optical")
                .status(DealerStatus.ACTIVE).build();
        lenient().when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.of(dealer));
        lenient().when(paymentRequestRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(paymentRequestRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(codeGeneratorService.nextCode(CodeType.PR)).thenReturn("PR-2611-001");
        lenient().when(userRepository.getReferenceById(SALES_ID)).thenReturn(user(SALES_ID, "sales"));
        lenient().when(userRepository.getReferenceById(ACCOUNTANT_ID)).thenReturn(user(ACCOUNTANT_ID, "accountant"));
        lenient().when(userRepository.findById(SALES_ID)).thenReturn(Optional.of(user(SALES_ID, "sales")));
        lenient().when(employeeRepository.findByUserId(SALES_ID)).thenReturn(Optional.of(
                Employee.builder().fullName("Tran Van Sales").phone("0901234567").build()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        if (clock != null) {
            clock.close();
        }
    }

    // ---------- createPaymentRequest ----------

    @Test
    @DisplayName("UTC001 createPaymentRequest: amount below the current debt")
    void createsAPaymentRequest() {
        readyToCreate();

        PaymentRequestCreatedResponse response = service.createPaymentRequest(creation(500_000, null, false));

        PaymentRequest saved = createdRequest();
        assertThat(saved.getRequestCode()).isEqualTo("PR-2611-001");
        assertThat(saved.getDealer()).isSameAs(dealer);
        assertThat(saved.getRequestAmount()).isEqualByComparingTo("500000");
        assertThat(saved.getTransferContent()).isEqualTo("PR2611001 41001");
        assertThat(saved.getStatus()).isEqualTo(PaymentRequestStatus.WAITING_EVIDENCE);
        assertThat(saved.getDebtAtCreation()).isEqualByComparingTo("1000000");
        assertThat(saved.getCreatedBy()).isEqualTo(SALES_ID);
        assertThat(saved.getNote()).isNull();
        assertThat(response.requestCode()).isEqualTo("PR-2611-001");
        assertThat(response.bankAccount()).isEqualTo(new BankAccount("VCB", "0123456789", "IPOMS JSC"));
    }

    @Test
    @DisplayName("UTC002 createPaymentRequest: amount equal to the current debt")
    void acceptsAnAmountEqualToTheDebt() {
        readyToCreate();

        service.createPaymentRequest(creation(1_000_000, null, false));

        assertThat(createdRequest().getRequestAmount()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("UTC003 createPaymentRequest: amount above the debt without confirmation")
    void asksToConfirmAnAmountAboveTheDebt() {
        signInAssignedSales();
        debt(1_000_000);

        assertError(() -> service.createPaymentRequest(creation(1_000_001, null, false)),
                ErrorCode.AMOUNT_ABOVE_DEBT, amount(1_000_000));
        verify(paymentRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC004 createPaymentRequest: confirmed amount above the debt")
    void acceptsAConfirmedAmountAboveTheDebt() {
        readyToCreate();

        service.createPaymentRequest(creation(1_500_000, null, true));

        PaymentRequest saved = createdRequest();
        assertThat(saved.getRequestAmount()).isEqualByComparingTo("1500000");
        assertThat(saved.getDebtAtCreation()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("UTC005 createPaymentRequest: Sales not assigned to the dealer")
    void refusesToCreateForAnUnassignedDealer() {
        signIn("SALES", SALES_ID);

        assertCreationRefused(ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC006 createPaymentRequest: dealer is inactive")
    void refusesToCreateForAnInactiveDealer() {
        signInAssignedSales();
        dealer.setStatus(DealerStatus.INACTIVE);

        assertCreationRefused(ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC007 createPaymentRequest: factory bank account is not configured")
    void refusesToCreateWithoutABankAccount() {
        signInAssignedSales();
        debt(1_000_000);

        assertCreationRefused(ErrorCode.BANK_ACCOUNT_NOT_SET);
    }

    @Test
    @DisplayName("UTC008 createPaymentRequest: dealer code with a special character")
    void keepsOnlyLettersAndDigitsInTheTransferContent() {
        readyToCreate();
        dealer.setDealerCode("41001_179");

        var response = service.createPaymentRequest(creation(500_000, null, false));

        assertThat(response.transferContent()).isEqualTo("PR2611001 41001179");
    }

    @Test
    @DisplayName("UTC009 createPaymentRequest: note with spaces around it")
    void trimsTheNote() {
        readyToCreate();

        service.createPaymentRequest(creation(500_000, " November debt ", false));

        assertThat(createdRequest().getNote()).isEqualTo("November debt");
    }

    @Test
    @DisplayName("UTC010 createPaymentRequest: blank note")
    void savesABlankNoteAsNull() {
        readyToCreate();

        service.createPaymentRequest(creation(500_000, "   ", false));

        assertThat(createdRequest().getNote()).isNull();
    }

    @Test
    @DisplayName("UTC011 createPaymentRequest: dealer does not exist")
    void refusesToCreateForAnUnknownDealer() {
        signIn("SALES", SALES_ID);
        when(dealerRepository.findByIdForUpdate(DEALER_ID)).thenReturn(Optional.empty());

        assertCreationRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC012 createPaymentRequest: not signed in")
    void refusesToCreateWithoutSigningIn() {
        assertCreationRefused(ErrorCode.UNAUTHORIZED);
        verifyNoInteractions(dealerRepository);
    }

    @Test
    @DisplayName("UTC013 createPaymentRequest: Accountant account")
    void onlySalesCanCreate() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);

        assertCreationRefused(ErrorCode.FORBIDDEN);
    }

    // ---------- submitEvidence ----------

    @Test
    @DisplayName("UTC014 submitEvidence: JPG, JPEG, PNG and PDF files for a waiting request")
    void submitsEvidenceOfEveryAcceptedType() {
        PaymentRequest request = readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);
        bankAccount("VCB", "0123456789", "IPOMS JSC");
        when(attachmentRepository.findByPaymentRequestId(REQUEST_ID)).thenReturn(List.of(receipt("application/pdf")));

        PaymentRequestDetailResponse response = service.submitEvidence(REQUEST_ID,
                List.of(file("a.JPG", JPG), file("b.jpeg", JPG), file("c.png", PNG), file("d.pdf", PDF)));

        ArgumentCaptor<Attachment> saved = ArgumentCaptor.forClass(Attachment.class);
        verify(attachmentRepository, times(4)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Attachment::getMimeType)
                .containsExactly("image/jpeg", "image/jpeg", "image/png", "application/pdf");
        assertThat(saved.getAllValues()).extracting(Attachment::getFileUrl)
                .containsExactly("stored/a.JPG", "stored/b.jpeg", "stored/c.png", "stored/d.pdf");
        assertThat(saved.getAllValues()).allSatisfy(file -> {
            assertThat(file.getPaymentRequest()).isSameAs(request);
            assertThat(file.getUploadedBy().getId()).isEqualTo(SALES_ID);
            assertThat(file.getFileSize()).isEqualTo(8);
        });
        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
        assertThat(request.getEvidenceSubmittedBy().getId()).isEqualTo(SALES_ID);
        assertThat(request.getEvidenceSubmittedAt()).isEqualTo(NOW);
        assertThat(response.createdBy()).isEqualTo("Tran Van Sales");
        assertThat(response.bankAccount().accountNumber()).isEqualTo("0123456789");
        assertThat(response.evidenceFiles()).extracting(EvidenceFile::fileName).containsExactly("receipt.pdf");
        assertThat(response.confirmedAmount()).isNull();
    }

    @Test
    @DisplayName("UTC015 submitEvidence: rejected request, creator without employee, no bank account")
    void submitsEvidenceAgainAfterARejection() {
        PaymentRequest request = readyToSubmit(PaymentRequestStatus.REJECTED);
        when(employeeRepository.findByUserId(SALES_ID)).thenReturn(Optional.empty());

        PaymentRequestDetailResponse response = service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF)));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
        assertThat(response.status()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
        assertThat(response.createdBy()).isNull();
        assertThat(response.bankAccount()).isNull();
    }

    @Test
    @DisplayName("UTC016 submitEvidence: evidence was already submitted")
    void refusesEvidenceForASubmittedRequest() {
        signInAssignedSales();
        lockedRequest(payment(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertError(() -> service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF))),
                ErrorCode.PAYMENT_EVIDENCE_NOT_ACCEPTED, "PR-2611-001", "EVIDENCE_SUBMITTED");
        verifyNoInteractions(fileStorageService);
    }

    @Test
    @DisplayName("UTC017 submitEvidence: files = null")
    void requiresAFileList() {
        assertFilesRefused(null, ErrorCode.PAYMENT_EVIDENCE_REQUIRED, "files");
    }

    @Test
    @DisplayName("UTC018 submitEvidence: empty file list")
    void requiresAtLeastOneFile() {
        assertFilesRefused(List.of(), ErrorCode.PAYMENT_EVIDENCE_REQUIRED, "files");
    }

    @Test
    @DisplayName("UTC019 submitEvidence: 5 files")
    void acceptsFiveFiles() {
        readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);

        service.submitEvidence(REQUEST_ID, Collections.nCopies(5, file("a.pdf", PDF)));

        verify(attachmentRepository, times(5)).save(any());
    }

    @Test
    @DisplayName("UTC020 submitEvidence: 6 files")
    void refusesSixFiles() {
        assertFilesRefused(Collections.nCopies(6, file("a.pdf", PDF)), ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
    }

    @Test
    @DisplayName("UTC021 submitEvidence: file of exactly 5 MB")
    void acceptsAFileOfFiveMegabytes() {
        PaymentRequest request = readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);

        service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF, FIVE_MB)));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
    }

    @Test
    @DisplayName("UTC022 submitEvidence: file of 5 MB + 1 byte")
    void refusesAFileAboveFiveMegabytes() {
        assertFileRefused(file("a.pdf", PDF, FIVE_MB + 1));
    }

    @Test
    @DisplayName("UTC023 submitEvidence: file of 0 bytes")
    void refusesAnEmptyFile() {
        assertFileRefused(file("a.pdf", ""));
    }

    @Test
    @DisplayName("UTC024 submitEvidence: null in the file list")
    void refusesANullFile() {
        assertFileRefused(null);
    }

    @Test
    @DisplayName("UTC025 submitEvidence: file name of 255 characters")
    void acceptsAFileNameOf255Characters() {
        PaymentRequest request = readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);

        service.submitEvidence(REQUEST_ID, List.of(file("a".repeat(251) + ".pdf", PDF)));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
    }

    @Test
    @DisplayName("UTC026 submitEvidence: file name of 256 characters")
    void refusesAFileNameOf256Characters() {
        assertFileRefused(file("a".repeat(252) + ".pdf", PDF));
    }

    @Test
    @DisplayName("UTC027 submitEvidence: file name = null")
    void refusesAFileWithoutName() {
        MultipartFile unnamed = mock(MultipartFile.class);
        when(unnamed.getSize()).thenReturn(8L);

        assertFileRefused(unnamed);
    }

    @Test
    @DisplayName("UTC028 submitEvidence: file name contains /")
    void refusesASlashInTheFileName() {
        assertFileRefused(file("../a.pdf", PDF));
    }

    @Test
    @DisplayName("UTC029 submitEvidence: file name contains \\")
    void refusesABackslashInTheFileName() {
        assertFileRefused(file("..\\a.pdf", PDF));
    }

    @Test
    @DisplayName("UTC030 submitEvidence: .jpg file with text content")
    void refusesAFalseJpg() {
        assertFileRefused(file("a.jpg", TEXT));
    }

    @Test
    @DisplayName("UTC031 submitEvidence: .png file with text content")
    void refusesAFalsePng() {
        assertFileRefused(file("a.png", TEXT));
    }

    @Test
    @DisplayName("UTC032 submitEvidence: .pdf file with text content")
    void refusesAFalsePdf() {
        assertFileRefused(file("a.pdf", TEXT));
    }

    @Test
    @DisplayName("UTC033 submitEvidence: .txt file")
    void refusesAnotherFileType() {
        assertFileRefused(file("a.txt", PDF));
    }

    @Test
    @DisplayName("UTC034 submitEvidence: the file cannot be read")
    void reportsAFileThatCannotBeRead() throws IOException {
        MultipartFile broken = mock(MultipartFile.class);
        when(broken.getSize()).thenReturn(8L);
        when(broken.getOriginalFilename()).thenReturn("a.pdf");
        when(broken.getInputStream()).thenThrow(new IOException("disk"));

        assertFilesRefused(List.of(broken), ErrorCode.FILE_STORAGE_ERROR);
    }

    @Test
    @DisplayName("UTC035 submitEvidence: reading the file stops with an error")
    void reportsAFileThatStopsWhileReading() throws IOException {
        InputStream input = mock(InputStream.class);
        when(input.readNBytes(8)).thenThrow(new IOException("disk"));
        MultipartFile broken = mock(MultipartFile.class);
        when(broken.getSize()).thenReturn(8L);
        when(broken.getOriginalFilename()).thenReturn("a.pdf");
        when(broken.getInputStream()).thenReturn(input);

        assertFilesRefused(List.of(broken), ErrorCode.FILE_STORAGE_ERROR);
        verify(input).close();
    }

    @Test
    @DisplayName("UTC036 submitEvidence: Sales not assigned to the dealer")
    void refusesEvidenceFromAnotherSales() {
        signIn("SALES", SALES_ID);
        when(paymentRequestRepository.findDealerIdByRequestId(REQUEST_ID)).thenReturn(Optional.of(DEALER_ID));

        assertError(() -> service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF))), ErrorCode.FORBIDDEN);
        verifyNoInteractions(fileStorageService);
    }

    @Test
    @DisplayName("UTC037 submitEvidence: request does not exist")
    void refusesEvidenceForAnUnknownRequest() {
        signIn("SALES", SALES_ID);

        assertError(() -> service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF))),
                ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC038 submitEvidence: the transaction rolls back")
    void removesTheStoredFilesAfterARollback() {
        submitTwoFilesAndComplete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(fileStorageService).delete("stored/a.pdf");
        verify(fileStorageService).delete("stored/b.pdf");
    }

    @Test
    @DisplayName("UTC039 submitEvidence: the transaction commits")
    void keepsTheStoredFilesAfterACommit() {
        submitTwoFilesAndComplete(TransactionSynchronization.STATUS_COMMITTED);

        verify(fileStorageService, never()).delete(any());
    }

    @Test
    @DisplayName("UTC040 submitEvidence: a stored file cannot be removed after the rollback")
    void removesTheOtherFilesWhenOneCannotBeRemoved() {
        doThrow(new AppException(ErrorCode.FILE_STORAGE_ERROR)).when(fileStorageService).delete("stored/a.pdf");

        submitTwoFilesAndComplete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(fileStorageService).delete("stored/b.pdf");
    }

    // ---------- findFactoryBankAccount ----------

    @Test
    @DisplayName("UTC041 findFactoryBankAccount: all three settings")
    void readsTheBankAccount() {
        bankAccount(" VCB ", "0123456789", "IPOMS JSC");

        assertThat(service.findFactoryBankAccount()).contains(new BankAccount("VCB", "0123456789", "IPOMS JSC"));
    }

    @Test
    @DisplayName("UTC042 findFactoryBankAccount: bank name is missing")
    void hasNoBankAccountWithoutBankName() {
        bankAccount(null, "0123456789", "IPOMS JSC");

        assertThat(service.findFactoryBankAccount()).isEmpty();
    }

    @Test
    @DisplayName("UTC043 findFactoryBankAccount: account number is missing")
    void hasNoBankAccountWithoutNumber() {
        bankAccount("VCB", null, "IPOMS JSC");

        assertThat(service.findFactoryBankAccount()).isEmpty();
    }

    @Test
    @DisplayName("UTC044 findFactoryBankAccount: account holder is missing")
    void hasNoBankAccountWithoutHolder() {
        bankAccount("VCB", "0123456789", null);

        assertThat(service.findFactoryBankAccount()).isEmpty();
    }

    @Test
    @DisplayName("UTC045 findFactoryBankAccount: account holder is blank")
    void hasNoBankAccountWithABlankHolder() {
        bankAccount("VCB", "0123456789", "   ");

        assertThat(service.findFactoryBankAccount()).isEmpty();
    }

    // ---------- cancelPaymentRequest ----------

    @Test
    @DisplayName("UTC046 cancelPaymentRequest: request waiting for evidence")
    void cancelsAWaitingRequest() {
        fixClock();
        signInAssignedSales();
        PaymentRequest request = lockedRequest(payment(PaymentRequestStatus.WAITING_EVIDENCE));

        PaymentRequestResponse response = service.cancelPaymentRequest(REQUEST_ID,
                new CancelPaymentRequest(" Wrong amount "));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED);
        assertThat(request.getCancelReason()).isEqualTo("Wrong amount");
        assertThat(request.getCancelledBy().getId()).isEqualTo(SALES_ID);
        assertThat(request.getCancelledAt()).isEqualTo(NOW);
        verify(paymentCancellationAudit).record("Wrong amount");
        assertThat(response.cancelledBy()).isEqualTo("sales");
        assertThat(response.cancelReason()).isEqualTo("Wrong amount");
    }

    @Test
    @DisplayName("UTC047 cancelPaymentRequest: rejected request")
    void cancelsARejectedRequest() {
        signInAssignedSales();
        PaymentRequest request = lockedRequest(payment(PaymentRequestStatus.REJECTED));

        service.cancelPaymentRequest(REQUEST_ID, new CancelPaymentRequest("Wrong amount"));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED);
    }

    @Test
    @DisplayName("UTC048 cancelPaymentRequest: evidence was already submitted")
    void refusesToCancelASubmittedRequest() {
        signInAssignedSales();
        PaymentRequest request = lockedRequest(payment(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertCancelRefused(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
    }

    @Test
    @DisplayName("UTC049 cancelPaymentRequest: Sales not assigned to the dealer")
    void refusesToCancelForAnotherSales() {
        signIn("SALES", SALES_ID);
        when(paymentRequestRepository.findDealerIdByRequestId(REQUEST_ID)).thenReturn(Optional.of(DEALER_ID));

        assertCancelRefused(ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("UTC050 cancelPaymentRequest: request does not exist")
    void refusesToCancelAnUnknownRequest() {
        signIn("SALES", SALES_ID);

        assertCancelRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- getRequests ----------

    @Test
    @DisplayName("UTC051 getRequests: Accountant sees the list and the totals of each status")
    void listsRequestsWithTotals() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        PaymentRequest waiting = payment(PaymentRequestStatus.WAITING_EVIDENCE);
        PaymentRequest confirmed = payment(PaymentRequestStatus.CONFIRMED);
        found(waiting, confirmed, confirmed);

        PaymentRequestPageResponse page = service.getRequests(new PaymentRequestFilter(), FIRST_PAGE);

        assertThat(page.content()).hasSize(3);
        assertThat(page.summary()).extracting(Summary::status).containsExactly(PaymentRequestStatus.values());
        assertThat(page.summary()).extracting(Summary::count).containsExactly(1L, 0L, 2L, 0L, 0L);
        assertThat(page.summary()).extracting(Summary::amount).containsExactly(
                amount(1_500_000), BigDecimal.ZERO, amount(3_000_000), BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Test
    @DisplayName("UTC052 getRequests: Sales sees only assigned dealers")
    void limitsTheListOfASales() {
        signIn("SALES", SALES_ID);
        found();

        service.getRequests(new PaymentRequestFilter(), FIRST_PAGE);

        assertThat(usedSpecs()).hasSize(2).allSatisfy(spec -> {
            CriteriaBuilder builder = run(spec);
            verify(builder).equal(any(), eq((Object) SALES_ID));
            verify(builder).exists(any());
        });
    }

    @Test
    @DisplayName("UTC053 getRequests: Dealer sees only its own requests")
    void limitsTheListOfADealer() {
        signIn("DEALER", 40L, DEALER_ID);
        found();

        service.getRequests(new PaymentRequestFilter(), FIRST_PAGE);

        assertThat(usedSpecs()).hasSize(2).allSatisfy(spec -> verify(run(spec)).equal(any(), eq((Object) DEALER_ID)));
    }

    @Test
    @DisplayName("UTC054 getRequests: Branch sees the requests of its dealer")
    void limitsTheListOfABranch() {
        signIn("BRANCH", 41L, DEALER_ID);
        found();

        service.getRequests(new PaymentRequestFilter(), FIRST_PAGE);

        assertThat(usedSpecs()).hasSize(2).allSatisfy(spec -> verify(run(spec)).equal(any(), eq((Object) DEALER_ID)));
    }

    @Test
    @DisplayName("UTC055 getRequests: dealer account without a dealer")
    void refusesADealerAccountWithoutDealer() {
        signIn("DEALER", 40L);

        assertError(() -> service.getRequests(new PaymentRequestFilter(), FIRST_PAGE), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC056 getRequests: sort column that is not allowed")
    void refusesAnUnknownSortColumn() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        Pageable byNote = PageRequest.of(0, 20, Sort.by("note"));

        assertError(() -> service.getRequests(new PaymentRequestFilter(), byNote), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(paymentRequestRepository);
    }

    @Test
    @DisplayName("UTC057 getRequests: the totals ignore the status filter only")
    void totalsIgnoreTheStatusFilter() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        found();
        PaymentRequestFilter filter = new PaymentRequestFilter();
        filter.setDealerId(DEALER_ID);
        filter.setStatus(PaymentRequestStatus.CONFIRMED);

        service.getRequests(filter, FIRST_PAGE);

        List<Specification<PaymentRequest>> specs = usedSpecs();
        CriteriaBuilder list = run(specs.get(0));
        verify(list).equal(any(), eq((Object) DEALER_ID));
        verify(list).equal(any(), eq((Object) PaymentRequestStatus.CONFIRMED));
        CriteriaBuilder totals = run(specs.get(1));
        verify(totals).equal(any(), eq((Object) DEALER_ID));
        verify(totals, never()).equal(any(), eq((Object) PaymentRequestStatus.CONFIRMED));
    }

    // ---------- getRequest ----------

    @Test
    @DisplayName("UTC058 getRequest: Accountant opens a confirmed request")
    void showsAConfirmedRequest() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        bankAccount("VCB", "0123456789", "IPOMS JSC");
        PaymentRequest request = stored(submitted(PaymentRequestStatus.CONFIRMED));
        request.setActualAmount(amount(1_500_000));
        request.setReceivedDate(LocalDate.of(2026, 11, 15));
        request.setBankRef("FT123");
        request.setDecidedBy(user(ACCOUNTANT_ID, "accountant"));
        request.setDecidedAt(NOW);
        when(paymentAllocationRepository.findByPaymentRequestIdOrderByIdAsc(REQUEST_ID)).thenReturn(List.of(
                PaymentAllocation.builder().rxOrder(delivered(1, 1_000_000, LocalDate.of(2026, 10, 1)))
                        .amount(amount(1_000_000)).build()));
        when(attachmentRepository.findByPaymentRequestId(REQUEST_ID))
                .thenReturn(List.of(receipt("application/pdf"), receipt("image/png")));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.dealerCode()).isEqualTo("41001");
        assertThat(response.salesName()).isEqualTo("Tran Van Sales");
        assertThat(response.salesPhone()).isEqualTo("0901234567");
        assertThat(response.createdBy()).isEqualTo("sales");
        assertThat(response.bankAccount().bankName()).isEqualTo("VCB");
        assertThat(response.allocations()).containsExactly(
                new PaymentRequestResponse.Allocation(1L, "RX-1", amount(1_000_000)));
        assertThat(response.unallocated()).isEqualByComparingTo("500000");
        assertThat(response.confirmedBy()).isEqualTo("accountant");
        assertThat(response.confirmedAt()).isEqualTo(NOW);
        assertThat(response.canDecide()).isFalse();
        assertThat(response.dealerStatus()).isEqualTo("CONFIRMED");
        PaymentRequestResponse.Evidence evidence = response.evidences().get(0);
        assertThat(evidence.submittedBy()).isEqualTo("sales");
        assertThat(evidence.rejectedBy()).isNull();
        assertThat(evidence.files()).extracting(PaymentRequestResponse.EvidenceFile::type)
                .containsExactly("PDF", "IMAGE");
        assertThat(evidence.files().get(0).url()).isEqualTo("/api/v1/payment-requests/50/evidence/7");
    }

    @Test
    @DisplayName("UTC059 getRequest: Accountant opens a request with submitted evidence")
    void accountantCanDecideASubmittedRequest() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.canDecide()).isTrue();
        assertThat(response.confirmedAt()).isNull();
        assertThat(response.unallocated()).isZero();
        assertThat(response.bankAccount()).isNull();
    }

    @Test
    @DisplayName("UTC060 getRequest: the assigned Sales opens the request they submitted")
    void submitterCannotDecide() {
        signInAssignedSales();
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.canDecide()).isFalse();
        assertThat(response.note()).isEqualTo("Internal note");
    }

    @Test
    @DisplayName("UTC061 getRequest: Sales not assigned to the dealer")
    void hidesTheRequestFromAnotherSales() {
        signIn("SALES", SALES_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC062 getRequest: Dealer opens its rejected request")
    void hidesInternalDataFromTheDealer() {
        signIn("DEALER", 40L, DEALER_ID);
        PaymentRequest request = stored(submitted(PaymentRequestStatus.REJECTED));
        request.setRejectReason("Wrong amount");

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.dealerStatus()).isEqualTo("UNDER_REVIEW");
        assertThat(response.note()).isNull();
        assertThat(response.rejectReason()).isNull();
        assertThat(response.evidences()).isEmpty();
        verifyNoInteractions(attachmentRepository);
    }

    @Test
    @DisplayName("UTC063 getRequest: Dealer opens the request of another dealer")
    void hidesTheRequestFromAnotherDealer() {
        signIn("DEALER", 40L, 2L);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertError(() -> service.getRequest(REQUEST_ID), ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC064 getRequest: Branch opens a cancelled request of its dealer")
    void hidesTheCancellationFromTheBranch() {
        signIn("BRANCH", 41L, DEALER_ID);
        stored(cancelled("Wrong amount", user(SALES_ID, "sales")));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.status()).isEqualTo(PaymentRequestStatus.CANCELLED);
        assertThat(response.cancelledBy()).isNull();
        assertThat(response.cancelReason()).isNull();
    }

    @Test
    @DisplayName("UTC065 getRequest: cancelled request with canceller and reason")
    void showsTheStoredCancellation() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(cancelled("Wrong amount", user(SALES_ID, "sales")));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.cancelledBy()).isEqualTo("sales");
        assertThat(response.cancelReason()).isEqualTo("Wrong amount");
        verifyNoInteractions(paymentCancellationAudit);
    }

    @Test
    @DisplayName("UTC066 getRequest: cancelled request without canceller")
    void showsACancellationWithoutCanceller() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(cancelled("Wrong amount", null));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.cancelledBy()).isNull();
        assertThat(response.cancelReason()).isEqualTo("Wrong amount");
    }

    @Test
    @DisplayName("UTC067 getRequest: old cancelled request, reason only in the audit log")
    void readsTheCancellationFromTheAuditLog() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(cancelled(null, null));
        when(paymentCancellationAudit.find(REQUEST_ID)).thenReturn(Optional.of(
                new PaymentCancellationAudit.Cancellation(SALES_ID, "Duplicate request")));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.cancelledBy()).isEqualTo("sales");
        assertThat(response.cancelReason()).isEqualTo("Duplicate request");
    }

    @Test
    @DisplayName("UTC068 getRequest: old cancelled request that is not in the audit log")
    void showsAnUnknownCancellation() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(cancelled(null, null));

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.cancelledBy()).isNull();
        assertThat(response.cancelReason()).isNull();
    }

    @Test
    @DisplayName("UTC069 getRequest: Accountant opens a rejected request")
    void showsTheRejection() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        PaymentRequest request = stored(submitted(PaymentRequestStatus.REJECTED));
        request.setRejectReason("Wrong amount");
        request.setDecidedBy(user(ACCOUNTANT_ID, "accountant"));
        request.setDecidedAt(NOW);

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.rejectReason()).isEqualTo("Wrong amount");
        PaymentRequestResponse.Evidence evidence = response.evidences().get(0);
        assertThat(evidence.rejectedBy()).isEqualTo("accountant");
        assertThat(evidence.rejectedAt()).isEqualTo(NOW);
        assertThat(evidence.rejectReason()).isEqualTo("Wrong amount");
    }

    @Test
    @DisplayName("UTC070 getRequest: old rejected request without creator, submitter and decider accounts")
    void showsARejectionWithoutAccounts() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        PaymentRequest request = stored(submitted(PaymentRequestStatus.REJECTED));
        request.setEvidenceSubmittedBy(null);
        request.setCreatedBy(99L);

        PaymentRequestResponse response = service.getRequest(REQUEST_ID);

        assertThat(response.createdBy()).isEqualTo("99");
        assertThat(response.salesName()).isEqualTo("99");
        assertThat(response.salesPhone()).isNull();
        assertThat(response.evidences().get(0).submittedBy()).isNull();
        assertThat(response.evidences().get(0).rejectedBy()).isNull();
    }

    @Test
    @DisplayName("UTC071 getRequest: no user in the security context")
    void nobodyCanDecideWithoutSigningIn() {
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertThat(service.getRequest(REQUEST_ID).canDecide()).isFalse();
    }

    @Test
    @DisplayName("UTC072 getRequest: request does not exist")
    void hasNoDetailOfAnUnknownRequest() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);

        assertError(() -> service.getRequest(999L), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- loadEvidence ----------

    @Test
    @DisplayName("UTC073 loadEvidence: Accountant opens a PDF receipt")
    void accountantOpensAReceipt() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));
        storedReceipt("application/pdf");
        Resource content = new ByteArrayResource(new byte[] {1});
        when(fileStorageService.load("payment-evidence/50/receipt.pdf")).thenReturn(content);

        var evidence = service.loadEvidence(REQUEST_ID, FILE_ID);

        assertThat(evidence.content()).isSameAs(content);
        assertThat(evidence.name()).isEqualTo("receipt.pdf");
        assertThat(evidence.mediaType()).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("UTC074 loadEvidence: the assigned Sales opens an image")
    void salesOpensAReceipt() {
        signInAssignedSales();
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));
        storedReceipt("IMAGE/PNG");

        assertThat(service.loadEvidence(REQUEST_ID, FILE_ID).mediaType()).isEqualTo("IMAGE/PNG");
    }

    @Test
    @DisplayName("UTC075 loadEvidence: Director account")
    void refusesTheReceiptToTheDirector() {
        signIn("DIRECTOR", 30L);

        assertReceiptRefused(ErrorCode.FORBIDDEN);
        verifyNoInteractions(paymentRequestRepository);
    }

    @Test
    @DisplayName("UTC076 loadEvidence: Sales not assigned to the dealer")
    void hidesTheReceiptFromAnotherSales() {
        signIn("SALES", SALES_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertReceiptRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC077 loadEvidence: file of another request")
    void refusesTheReceiptOfAnotherRequest() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));

        assertReceiptRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC078 loadEvidence: file without type")
    void refusesAReceiptWithoutType() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));
        storedReceipt(null);

        assertReceiptRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC079 loadEvidence: HTML file")
    void refusesAnHtmlReceipt() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));
        storedReceipt("text/html");

        assertReceiptRefused(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- preview ----------

    @Test
    @DisplayName("UTC080 preview: the payment covers the oldest order and half of the next one")
    void previewsAPartialPayment() {
        readyToReconcile();

        PaymentAllocationPreview preview = service.preview(REQUEST_ID, amount(1_500_000));

        assertThat(preview.rows()).extracting(Row::orderCode).containsExactly("RX-1", "RX-2");
        assertThat(preview.rows()).extracting(Row::amount).containsExactly(amount(1_000_000), amount(500_000));
        assertThat(preview.rows()).extracting(Row::owedAfter).containsExactly(BigDecimal.ZERO, amount(500_000));
        assertThat(preview.prepayment()).isZero();
        assertThat(preview.before().overdueCount()).isEqualTo(1);
        assertThat(preview.after().currentDebt()).isEqualByComparingTo("500000");
        assertThat(preview.after().creditUsed()).isEqualByComparingTo("1000000");
        assertThat(preview.after().availableCredit()).isEqualByComparingTo("4000000");
        assertThat(preview.after().overdueCount()).isZero();
        assertThat(preview.after().status()).isEqualTo(CreditStatusResponse.CreditStatus.NORMAL);
    }

    @Test
    @DisplayName("UTC081 preview: the payment is higher than the debt")
    void previewsAPrepayment() {
        readyToReconcile();

        PaymentAllocationPreview preview = service.preview(REQUEST_ID, amount(2_500_000));

        assertThat(preview.rows()).hasSize(2);
        assertThat(preview.prepayment()).isEqualByComparingTo("500000");
        assertThat(preview.after().currentDebt()).isZero();
        assertThat(preview.after().creditUsed()).isZero();
    }

    @Test
    @DisplayName("UTC082 preview: actualAmount = 0")
    void refusesAZeroAmount() {
        assertPreviewRefused(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("UTC083 preview: actualAmount = -1")
    void refusesANegativeAmount() {
        assertPreviewRefused(amount(-1));
    }

    @Test
    @DisplayName("UTC084 preview: actualAmount = 100.5")
    void refusesADecimalAmount() {
        assertPreviewRefused(new BigDecimal("100.5"));
    }

    @Test
    @DisplayName("UTC085 preview: actualAmount = null")
    void refusesAMissingAmount() {
        assertPreviewRefused(null);
    }

    @Test
    @DisplayName("UTC086 preview: only the overdue order is paid in part")
    void countsTheOverdueDays() {
        readyToReconcile();
        parameter("CREDIT_WARNING_PERCENT", "40");

        PaymentAllocationPreview preview = service.preview(REQUEST_ID, amount(500_000));

        assertThat(preview.rows()).singleElement().satisfies(row -> {
            assertThat(row.orderCode()).isEqualTo("RX-1");
            assertThat(row.dueDate()).isEqualTo(LocalDate.of(2026, 10, 31));
            assertThat(row.overdueDays()).isEqualTo(16);
            assertThat(row.owedAfter()).isEqualByComparingTo("500000");
        });
        assertThat(preview.after().overdueCount()).isEqualTo(1);
        assertThat(preview.after().creditUsed()).isEqualByComparingTo("2000000");
        assertThat(preview.after().status()).isEqualTo(CreditStatusResponse.CreditStatus.NEAR_LIMIT);
    }

    @Test
    @DisplayName("UTC087 preview: paid order, own payment term and invalid parameters")
    void skipsPaidOrdersAndUsesDefaults() {
        readyToReconcile();
        when(paymentAllocationRepository.sumByOrderId(1L)).thenReturn(amount(1_000_000));
        orders.get(1).setPaymentTermDays(7);
        parameter("DEFAULT_PAYMENT_TERM_DAYS", "abc");
        parameter("CREDIT_WARNING_PERCENT", "abc");

        PaymentAllocationPreview preview = service.preview(REQUEST_ID, amount(500_000));

        assertThat(preview.rows()).singleElement().satisfies(row -> {
            assertThat(row.orderCode()).isEqualTo("RX-2");
            assertThat(row.dueDate()).isEqualTo(LocalDate.of(2026, 11, 12));
            assertThat(row.overdueDays()).isEqualTo(4);
        });
        assertThat(preview.after().status()).isEqualTo(CreditStatusResponse.CreditStatus.NORMAL);
    }

    // ---------- confirm ----------

    @Test
    @DisplayName("UTC088 confirm: the payment is allocated to the oldest orders")
    void confirmsAPayment() {
        PaymentRequest request = readyToReconcile();
        request.setRejectReason("Wrong amount");

        PaymentRequestResponse response = service.confirm(REQUEST_ID, confirmation(1_500_000));

        ArgumentCaptor<PaymentAllocation> saved = ArgumentCaptor.forClass(PaymentAllocation.class);
        verify(paymentAllocationRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(PaymentAllocation::getAmount)
                .containsExactly(amount(1_000_000), amount(500_000));
        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.CONFIRMED);
        assertThat(request.getActualAmount()).isEqualByComparingTo("1500000");
        assertThat(request.getReceivedDate()).isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(request.getBankRef()).isEqualTo("FT123");
        assertThat(request.getDecidedBy().getId()).isEqualTo(ACCOUNTANT_ID);
        assertThat(request.getDecidedAt()).isEqualTo(NOW);
        assertThat(request.getRejectReason()).isNull();
        assertThat(response.overduePaidOrders()).containsExactly(
                new PaymentRequestResponse.Allocation(1L, "RX-1", amount(1_000_000)));
        assertThat(response.releasedOrderCodes()).isEmpty();
    }

    @Test
    @DisplayName("UTC089 confirm: the creator did not submit the evidence")
    void creatorCanConfirmTheEvidenceOfAnotherUser() {
        PaymentRequest request = readyToReconcile();
        request.setCreatedBy(ACCOUNTANT_ID);

        service.confirm(REQUEST_ID, confirmation(1_500_000));

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.CONFIRMED);
    }

    @Test
    @DisplayName("UTC090 confirm: the user submitted the evidence")
    void submitterCannotConfirm() {
        PaymentRequest request = toDecide();
        request.setEvidenceSubmittedBy(user(ACCOUNTANT_ID, "accountant"));

        assertConfirmRefused(ErrorCode.PAYMENT_SELF_DECISION);
    }

    @Test
    @DisplayName("UTC091 confirm: outdated version")
    void refusesToConfirmAnOutdatedVersion() {
        toDecide().setVersion(4);

        assertConfirmRefused(ErrorCode.STALE_DATA);
    }

    @Test
    @DisplayName("UTC092 confirm: evidence is not submitted")
    void refusesToConfirmWithoutEvidence() {
        toDecide().setStatus(PaymentRequestStatus.WAITING_EVIDENCE);

        assertConfirmRefused(ErrorCode.PAYMENT_REQUEST_STATE_CHANGED);
    }

    @Test
    @DisplayName("UTC093 confirm: bank reference of another confirmed request")
    void refusesADuplicateBankReference() {
        toDecide();
        when(paymentRequestRepository.existsByBankRefIgnoreCaseAndStatusAndIdNot(
                "FT123", PaymentRequestStatus.CONFIRMED, REQUEST_ID)).thenReturn(true);

        assertConfirmRefused(ErrorCode.DUPLICATE_RESOURCE, "bankRef", "FT123");
    }

    @Test
    @DisplayName("UTC094 confirm: the lower debt releases a held order")
    void returnsTheReleasedOrders() {
        readyToReconcile();
        when(creditCalculationService.releaseHeldOrders(DEALER_ID))
                .thenReturn(List.of(RxOrder.builder().id(3L).orderCode("RX-3").build()));

        PaymentRequestResponse response = service.confirm(REQUEST_ID, confirmation(500_000));

        assertThat(response.releasedOrderCodes()).containsExactly("RX-3");
        assertThat(response.overduePaidOrders()).isEmpty();
    }

    @Test
    @DisplayName("UTC095 confirm: request does not exist")
    void refusesToConfirmAnUnknownRequest() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);

        assertError(() -> service.confirm(999L, confirmation(1_500_000)), ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---------- reject ----------

    @Test
    @DisplayName("UTC096 reject: evidence is refused with a reason")
    void rejectsAPayment() {
        fixClock();
        PaymentRequest request = toDecide();

        PaymentRequestResponse response = service.reject(REQUEST_ID, rejection());

        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.REJECTED);
        assertThat(request.getRejectReason()).isEqualTo("Wrong amount");
        assertThat(request.getDecidedBy().getId()).isEqualTo(ACCOUNTANT_ID);
        assertThat(request.getDecidedAt()).isEqualTo(NOW);
        assertThat(response.rejectReason()).isEqualTo("Wrong amount");
        verify(paymentAllocationRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC097 reject: the user submitted the evidence")
    void submitterCannotReject() {
        PaymentRequest request = toDecide();
        request.setEvidenceSubmittedBy(user(ACCOUNTANT_ID, "accountant"));

        assertRejectRefused(request, ErrorCode.PAYMENT_SELF_DECISION);
    }

    @Test
    @DisplayName("UTC098 reject: outdated version")
    void refusesToRejectAnOutdatedVersion() {
        PaymentRequest request = toDecide();
        request.setVersion(4);

        assertRejectRefused(request, ErrorCode.STALE_DATA);
    }

    // ---------- export ----------

    @Test
    @DisplayName("UTC099 export: two requests, no filter")
    void exportsTheRequests() {
        fixClock();
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        PaymentRequest confirmed = submitted(PaymentRequestStatus.CONFIRMED);
        confirmed.setBankRef("FT123");
        confirmed.setDecidedBy(user(ACCOUNTANT_ID, "accountant"));
        PaymentRequest imported = payment(PaymentRequestStatus.WAITING_EVIDENCE);
        imported.setId(51L);
        imported.setCreatedBy(null);
        found(confirmed, imported);
        when(paymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc(List.of(50L, 51L))).thenReturn(List.of(
                PaymentAllocation.builder().paymentRequest(confirmed).amount(amount(1_000_000)).allocatedAt(NOW)
                        .rxOrder(delivered(1, 1_000_000, LocalDate.of(2026, 10, 1))).build()));
        PaymentRequestFilter filter = new PaymentRequestFilter();
        filter.setKeyword("  ");
        byte[] file = {1, 2};
        when(excelExporter.export(ArgumentMatchers.<List<WorkbookSheet>>any())).thenReturn(file);

        assertThat(service.export(filter)).isSameAs(file);

        List<WorkbookSheet> sheets = exportedSheets();
        assertThat(sheets).extracting(WorkbookSheet::name)
                .containsExactly("Metadata", "Payments", "Totals", "Allocations");
        assertThat(sheets.get(0).rows()).contains(List.of("Exported at", NOW), List.of("Rows", 2),
                List.of("Keyword", "All"), List.of("Dealer", "All"), List.of("Sales", "All"), List.of("Status", "All"),
                List.of("Evidence submitted from", "All"), List.of("Evidence submitted to", "All"));
        List<Object> first = sheets.get(1).rows().get(0);
        assertThat(first.subList(0, 4)).containsExactly("PR-2611-001", "41001", "Sao Mai Optical", "Tran Van Sales");
        assertThat(first.get(9)).isEqualTo("FT123");
        assertThat(first.get(11)).isEqualTo("accountant");
        List<Object> second = sheets.get(1).rows().get(1);
        assertThat(second.get(3)).isEqualTo("");
        assertThat(second.get(9)).isEqualTo("");
        assertThat(second.get(11)).isEqualTo("");
        assertThat(sheets.get(2).rows()).contains(List.of(PaymentRequestStatus.CONFIRMED, 1, amount(1_500_000)));
        assertThat(sheets.get(3).rows()).containsExactly(List.of("PR-2611-001", "RX-1", amount(1_000_000), NOW));
        ArgumentCaptor<AuthEvent> event = ArgumentCaptor.forClass(AuthEvent.class);
        verify(authEventRepository).save(event.capture());
        assertThat(event.getValue().getUserId()).isEqualTo(ACCOUNTANT_ID);
        assertThat(event.getValue().getEventType()).isEqualTo(AuthEventType.EXPORT);
        assertThat(event.getValue().getDetail()).isEqualTo("Payment request export; rows=2");
    }

    @Test
    @DisplayName("UTC100 export: every filter is set")
    void writesTheFiltersInTheFile() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        found(submitted(PaymentRequestStatus.CONFIRMED));
        when(dealerRepository.findById(DEALER_ID)).thenReturn(Optional.of(dealer));
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(
                Employee.builder().fullName("Tran Van Sales").build()));

        service.export(fullFilter());

        assertThat(exportedSheets().get(0).rows()).contains(List.of("Keyword", "PR-26"),
                List.of("Dealer", "41001 - Sao Mai Optical"), List.of("Sales", "Tran Van Sales"),
                List.of("Status", "CONFIRMED"), List.of("Evidence submitted from", LocalDate.of(2026, 11, 1)),
                List.of("Evidence submitted to", LocalDate.of(2026, 11, 30)));
    }

    @Test
    @DisplayName("UTC101 export: the dealer and the Sales of the filter do not exist")
    void writesTheIdsOfUnknownFilters() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        found(submitted(PaymentRequestStatus.CONFIRMED));

        service.export(fullFilter());

        assertThat(exportedSheets().get(0).rows()).contains(List.of("Dealer", "1"), List.of("Sales", "5"));
    }

    @Test
    @DisplayName("UTC102 export: no request matches")
    void refusesAnEmptyExport() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        found();

        assertExportRefused(ErrorCode.EXPORT_NO_DATA);
    }

    @Test
    @DisplayName("UTC103 export: 10,000 requests")
    void exportsTenThousandRequests() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        foundTotal(10_000);

        service.export(new PaymentRequestFilter());

        assertThat(exportedSheets()).hasSize(4);
    }

    @Test
    @DisplayName("UTC104 export: 10,001 requests")
    void refusesMoreThanTenThousandRequests() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        foundTotal(10_001);

        assertExportRefused(ErrorCode.EXPORT_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("UTC105 export: the file cannot be created")
    void reportsAFileThatCannotBeCreated() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        found(submitted(PaymentRequestStatus.CONFIRMED));
        when(excelExporter.export(ArgumentMatchers.<List<WorkbookSheet>>any()))
                .thenThrow(new IllegalStateException("disk full"));

        assertError(() -> service.export(new PaymentRequestFilter()), ErrorCode.EXPORT_FILE_CREATION_FAILED);
    }

    // ---------- fixtures ----------

    private void fixClock() {
        clock = mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);
        clock.when(DateTimeUtils::today).thenReturn(NOW.toLocalDate());
    }

    private static void signIn(String role, Long userId) {
        signIn(role, userId, null);
    }

    private static void signIn(String role, Long userId, Long dealerId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(userId).dealerId(dealerId).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void signInAssignedSales() {
        signIn("SALES", SALES_ID);
        when(salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_ID))
                .thenReturn(true);
    }

    private void readyToCreate() {
        signInAssignedSales();
        debt(1_000_000);
        bankAccount("VCB", "0123456789", "IPOMS JSC");
    }

    private PaymentRequest readyToSubmit(PaymentRequestStatus status) {
        fixClock();
        signInAssignedSales();
        TransactionSynchronizationManager.initSynchronization();
        lenient().when(fileStorageService.store(any(), eq("payment-evidence/50")))
                .thenAnswer(call -> "stored/" + call.<MultipartFile>getArgument(0).getOriginalFilename());
        return lockedRequest(payment(status));
    }

    private void submitTwoFilesAndComplete(int transactionStatus) {
        readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);

        service.submitEvidence(REQUEST_ID, List.of(file("a.pdf", PDF), file("b.pdf", PDF)));
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCompletion(transactionStatus));
    }

    /** Request 50 has evidence from user 10; dealer 1 owes RX-1 (overdue) and RX-2, 1,000,000 VND each. */
    private PaymentRequest readyToReconcile() {
        fixClock();
        debt(2_000_000);
        orders = List.of(delivered(1, 1_000_000, LocalDate.of(2026, 10, 1)),
                delivered(2, 1_000_000, LocalDate.of(2026, 11, 5)));
        when(rxOrderRepository
                .findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(DEALER_ID))
                .thenReturn(orders);
        lenient().when(paymentAllocationRepository.sumByOrderId(any())).thenReturn(BigDecimal.ZERO);
        return toDecide();
    }

    private PaymentRequest toDecide() {
        signIn("ACCOUNTANT", ACCOUNTANT_ID);
        return stored(submitted(PaymentRequestStatus.EVIDENCE_SUBMITTED));
    }

    private void debt(long currentDebt) {
        lenient().when(creditCalculationService.calculate(DEALER_ID, false)).thenReturn(CreditStatusResponse.builder()
                .creditLimit(amount(5_000_000)).currentDebt(amount(currentDebt)).openOrders(amount(500_000))
                .creditUsed(amount(currentDebt + 500_000)).availableCredit(amount(4_500_000 - currentDebt))
                .prepayment(BigDecimal.ZERO).overdueCount(1)
                .status(CreditStatusResponse.CreditStatus.NORMAL).build());
    }

    private void bankAccount(String bankName, String accountNumber, String accountHolder) {
        parameter("FACTORY_BANK_NAME", bankName);
        parameter("FACTORY_BANK_ACCOUNT_NO", accountNumber);
        parameter("FACTORY_BANK_ACCOUNT_NAME", accountHolder);
    }

    private void parameter(String key, String value) {
        if (value != null) {
            lenient().when(systemParameterRepository.findByParamKey(key))
                    .thenReturn(Optional.of(SystemParameter.builder().paramKey(key).paramValue(value).build()));
        }
    }

    private PaymentRequest lockedRequest(PaymentRequest request) {
        when(paymentRequestRepository.findDealerIdByRequestId(REQUEST_ID)).thenReturn(Optional.of(DEALER_ID));
        when(paymentRequestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    private PaymentRequest stored(PaymentRequest request) {
        when(paymentRequestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        return request;
    }

    private void found(PaymentRequest... requests) {
        when(paymentRequestRepository.findAll(ArgumentMatchers.<Specification<PaymentRequest>>any(),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of(requests)));
    }

    private void foundTotal(long total) {
        when(paymentRequestRepository.findAll(ArgumentMatchers.<Specification<PaymentRequest>>any(),
                any(Pageable.class))).thenReturn(new PageImpl<>(
                        List.of(submitted(PaymentRequestStatus.CONFIRMED)), PageRequest.of(0, 1), total));
    }

    private List<Specification<PaymentRequest>> usedSpecs() {
        ArgumentCaptor<Specification<PaymentRequest>> specs = ArgumentCaptor.captor();
        verify(paymentRequestRepository, times(2)).findAll(specs.capture(), any(Pageable.class));
        return specs.getAllValues();
    }

    /** Builds the query of a specification on mocks, so that its conditions can be verified. */
    @SuppressWarnings("unchecked")
    private static CriteriaBuilder run(Specification<PaymentRequest> spec) {
        CriteriaBuilder builder = mock(CriteriaBuilder.class, Answers.RETURNS_DEEP_STUBS);
        spec.toPredicate(mock(Root.class, Answers.RETURNS_DEEP_STUBS),
                mock(CriteriaQuery.class, Answers.RETURNS_DEEP_STUBS), builder);
        return builder;
    }

    private List<WorkbookSheet> exportedSheets() {
        ArgumentCaptor<List<WorkbookSheet>> sheets = ArgumentCaptor.captor();
        verify(excelExporter).export(sheets.capture());
        return sheets.getValue();
    }

    private void storedReceipt(String mediaType) {
        when(attachmentRepository.findByIdAndPaymentRequestId(FILE_ID, REQUEST_ID))
                .thenReturn(Optional.of(receipt(mediaType)));
    }

    private static Attachment receipt(String mediaType) {
        return Attachment.builder().id(FILE_ID).fileName("receipt.pdf").fileSize(1024).mimeType(mediaType)
                .fileUrl("payment-evidence/50/receipt.pdf").build();
    }

    private static MultipartFile file(String name, String header) {
        return new MockMultipartFile("files", name, null, HexFormat.of().parseHex(header));
    }

    private static MultipartFile file(String name, String header, int size) {
        return new MockMultipartFile("files", name, null, Arrays.copyOf(HexFormat.of().parseHex(header), size));
    }

    private PaymentRequest payment(PaymentRequestStatus status) {
        return PaymentRequest.builder().id(REQUEST_ID).requestCode("PR-2611-001").dealer(dealer).status(status)
                .requestAmount(amount(1_500_000)).transferContent("PR2611001 41001").note("Internal note")
                .debtAtCreation(amount(2_000_000)).createdBy(SALES_ID).version(3).build();
    }

    private PaymentRequest submitted(PaymentRequestStatus status) {
        PaymentRequest request = payment(status);
        request.setEvidenceSubmittedBy(user(SALES_ID, "sales"));
        request.setEvidenceSubmittedAt(SUBMITTED_AT);
        return request;
    }

    private PaymentRequest cancelled(String reason, User cancelledBy) {
        PaymentRequest request = payment(PaymentRequestStatus.CANCELLED);
        request.setCancelReason(reason);
        request.setCancelledBy(cancelledBy);
        return request;
    }

    private RxOrder delivered(long id, long total, LocalDate deliveredDate) {
        return RxOrder.builder().id(id).orderCode("RX-" + id).totalAmount(amount(total))
                .deliveredDate(deliveredDate.atStartOfDay()).build();
    }

    private static User user(Long id, String username) {
        return User.builder().id(id).username(username).build();
    }

    private static CreatePaymentRequest creation(long requestAmount, String note, boolean confirmAboveDebt) {
        return new CreatePaymentRequest(DEALER_ID, BigDecimal.valueOf(requestAmount), note, confirmAboveDebt);
    }

    private static ConfirmPaymentRequest confirmation(long actualAmount) {
        ConfirmPaymentRequest input = new ConfirmPaymentRequest();
        input.setActualAmount(BigDecimal.valueOf(actualAmount));
        input.setReceivedDate(LocalDate.of(2026, 11, 15));
        input.setBankRef(" FT123 ");
        input.setVersion(3);
        return input;
    }

    private static RejectPaymentRequest rejection() {
        RejectPaymentRequest input = new RejectPaymentRequest();
        input.setReason(" Wrong amount ");
        input.setVersion(3);
        return input;
    }

    private static PaymentRequestFilter fullFilter() {
        PaymentRequestFilter filter = new PaymentRequestFilter();
        filter.setKeyword(" PR-26 ");
        filter.setDealerId(DEALER_ID);
        filter.setSalesEmployeeId(5L);
        filter.setStatus(PaymentRequestStatus.CONFIRMED);
        filter.setFromDate(LocalDate.of(2026, 11, 1));
        filter.setToDate(LocalDate.of(2026, 11, 30));
        return filter;
    }

    private PaymentRequest createdRequest() {
        ArgumentCaptor<PaymentRequest> saved = ArgumentCaptor.forClass(PaymentRequest.class);
        verify(paymentRequestRepository).save(saved.capture());
        return saved.getValue();
    }

    // ---------- assertions ----------

    private static void assertError(ThrowingCallable call, ErrorCode expected, Object... args) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class, exception -> {
            assertThat(exception.getErrorCode()).isEqualTo(expected);
            assertThat(exception.getArgs()).containsExactly(args);
        });
    }

    private void assertCreationRefused(ErrorCode expected) {
        assertError(() -> service.createPaymentRequest(creation(500_000, null, false)), expected);
        verify(paymentRequestRepository, never()).save(any());
    }

    private void assertFileRefused(MultipartFile file) {
        assertFilesRefused(Collections.singletonList(file), ErrorCode.INVALID_PAYMENT_EVIDENCE_FILES);
    }

    private void assertFilesRefused(List<MultipartFile> files, ErrorCode expected, Object... args) {
        PaymentRequest request = readyToSubmit(PaymentRequestStatus.WAITING_EVIDENCE);

        assertError(() -> service.submitEvidence(REQUEST_ID, files), expected, args);
        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.WAITING_EVIDENCE);
        verify(fileStorageService, never()).store(any(), any());
        verify(attachmentRepository, never()).save(any());
    }

    private void assertCancelRefused(ErrorCode expected) {
        assertError(() -> service.cancelPaymentRequest(REQUEST_ID, new CancelPaymentRequest("Wrong amount")),
                expected);
        verify(paymentRequestRepository, never()).saveAndFlush(any());
        verifyNoInteractions(paymentCancellationAudit);
    }

    private void assertReceiptRefused(ErrorCode expected) {
        assertError(() -> service.loadEvidence(REQUEST_ID, FILE_ID), expected);
        verifyNoInteractions(fileStorageService);
    }

    private void assertPreviewRefused(BigDecimal actualAmount) {
        toDecide();

        assertError(() -> service.preview(REQUEST_ID, actualAmount), ErrorCode.BAD_REQUEST);
        verifyNoInteractions(creditCalculationService);
    }

    private void assertConfirmRefused(ErrorCode expected, Object... args) {
        assertError(() -> service.confirm(REQUEST_ID, confirmation(1_500_000)), expected, args);
        verify(paymentAllocationRepository, never()).save(any());
        verify(paymentRequestRepository, never()).saveAndFlush(any());
    }

    private void assertRejectRefused(PaymentRequest request, ErrorCode expected) {
        assertError(() -> service.reject(REQUEST_ID, rejection()), expected);
        assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.EVIDENCE_SUBMITTED);
        verify(paymentRequestRepository, never()).saveAndFlush(any());
    }

    private void assertExportRefused(ErrorCode expected) {
        assertError(() -> service.export(new PaymentRequestFilter()), expected);
        verifyNoInteractions(excelExporter, authEventRepository);
    }

    // ---------- regression tests without a sheet case ----------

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
