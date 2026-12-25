package vn.ipoms.service.dealer.impl;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.audit.DealerAuditHistoryReader;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.CreateBranchRequest;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerDetailResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.dto.request.dealer.ReassignSalesRequest;
import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.BranchSpecification;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.DealerSpecification;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.UserAccountService;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.DateTimeUtils;

/**
 * Data scope: a dealer or branch account only sees its own dealer, a Sales sees the dealers
 * currently assigned to them, factory staff see every dealer.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealerServiceImpl implements DealerService {

    private static final String MIN_CREDIT_LIMIT = "MIN_CREDIT_LIMIT";
    private static final String DEFAULT_PAYMENT_TERM_DAYS = "DEFAULT_PAYMENT_TERM_DAYS";
    private static final String MAX_DISCOUNT_PERCENT = "MAX_DISCOUNT_PERCENT";
    private static final SecureRandom PASSWORD_RANDOM = new SecureRandom();
    private static final Pattern BRANCH_CODE_PATTERN =
            Pattern.compile("CN-?([0-9]{1,8})", Pattern.CASE_INSENSITIVE);

    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final DealerMapper dealerMapper;
    private final RxOrderService rxOrderService;
    private final SystemParameterService systemParameterService;
    private final UserAccountService userAccountService;
    private final MessageSource messageSource;
    private final CodeGeneratorService codeGeneratorService;
    private final ApprovalRequestService approvalRequestService;
    private final PlatformTransactionManager transactionManager;

    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SystemParameterRepository systemParameterRepository;
    private final AttachmentRepository attachmentRepository;
    private final CreditCalculationService creditCalculationService;
    private final DealerAuditHistoryReader dealerAuditHistoryReader;

    @Override
    public PageResponse<DealerResponse> getDealers(DealerFilter filter, Pageable pageable) {
        // Dealer and branch accounts read their own dealer through GET /dealers/me.
        if (SecurityUtils.getCurrentDealerScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        Specification<Dealer> spec = Specification.where(DealerSpecification.keyword(filter.getKeyword()))
                .and(DealerSpecification.status(filter.getStatus()))
                .and(DealerSpecification.statusIn(filter.getStatuses()))
                .and(DealerSpecification.codeStatus(filter.getCodeStatus()))
                .and(DealerSpecification.assignedToSalesEmployee(filter.getSalesEmployeeId()));
        if (isSales()) {
            spec = spec.and(DealerSpecification.assignedToSalesUser(currentUserId()));
        }
        List<Dealer> dealers = dealerRepository.findAll(spec);
        var dealerIds = dealers.stream().map(Dealer::getId).toList();
        var summaries = creditCalculationService.calculateSummaries(dealerIds);

        Map<Long, Long> branchCounts = dealerIds.isEmpty()
                ? Map.of()
                : branchRepository.countBranchesByDealerIds(dealerIds).stream()
                        .collect(Collectors.toMap(
                                BranchRepository.DealerBranchCount::getDealerId,
                                BranchRepository.DealerBranchCount::getBranchCount));

        Map<Long, Employee> salesByDealer = dealerIds.isEmpty()
                ? Map.of()
                : salesAssignmentRepository.findCurrentActiveSalesByDealerIds(dealerIds).stream()
                        .collect(Collectors.toMap(
                                assignment -> assignment.getDealer().getId(),
                                SalesAssignment::getSalesEmployee));

        List<DealerResponse> all = dealers.stream()
                .map(dealer -> enrich(
                        dealer,
                        false,
                        summaries.get(dealer.getId()),
                        branchCounts.getOrDefault(dealer.getId(), 0L),
                        salesByDealer.get(dealer.getId())))
                .filter(response -> filter.getCreditStatus() == null
                        || response.getCreditStatus() == filter.getCreditStatus())
                .filter(response -> !Boolean.TRUE.equals(filter.getOverdueOnly()) || response.getOverdueCount() > 0)
                .filter(response -> !Boolean.TRUE.equals(filter.getDueSoonOnly()) || response.getDueSoonCount() > 0)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        var requestedOrder = pageable.getSort().stream().findFirst().orElse(null);
        String property = requestedOrder == null ? "dealerCode" : requestedOrder.getProperty();
        Comparator<DealerResponse> comparator = switch (property) {
            case "availableCredit" -> Comparator.comparing(DealerResponse::getAvailableCredit,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "createdAt" -> Comparator.comparing(DealerResponse::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "name" -> Comparator.comparing(DealerResponse::getName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "salesName" -> Comparator.comparing(DealerResponse::getSalesName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "creditLimit" -> Comparator.comparing(DealerResponse::getCreditLimit,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "currentDebt" -> Comparator.comparing(DealerResponse::getCurrentDebt,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "creditUsed" -> Comparator.comparing(DealerResponse::getCreditUsed,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "status" -> Comparator.comparing(DealerResponse::getStatus,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "openOrders" -> Comparator.comparing(DealerResponse::getOpenOrders,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "creditStatus" -> Comparator.comparing(DealerResponse::getCreditStatus,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "overdueAmount" -> Comparator.comparing(DealerResponse::getOverdueAmount,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "dealerCode" -> Comparator.comparing(DealerResponse::getDealerCode,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            // UC-AC-01: only the columns of the dealer lists can be sorted on.
            default -> throw new AppException(ErrorCode.BAD_REQUEST);
        };
        if (requestedOrder != null && requestedOrder.isDescending()) comparator = comparator.reversed();
        all.sort(comparator.thenComparing(DealerResponse::getDealerCode,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        int from = Math.min((int) pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        List<DealerResponse> content = List.copyOf(all.subList(from, to));
        int totalPages = all.isEmpty() ? 0 : (int) Math.ceil((double) all.size() / pageable.getPageSize());
        return new PageResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(),
                all.size(), totalPages, to >= all.size());
    }

    @Override
    public DealerDetailResponse getDealerDetail(Long dealerId) {
        requireAssignedDealer(dealerId);
        Dealer dealer = dealerRepository.findWithHeadOfficeUserById(dealerId)
                .orElseThrow(ResourceNotFoundException::new);

        boolean loginLocked = dealer.getHeadOfficeUser().getStatus() == UserAccountStatus.LOCKED;
        String salesName = salesAssignmentRepository.findCurrentActiveSales(dealerId)
                .map(Employee::getFullName)
                .orElse(null);
        String createdBy = Optional.ofNullable(dealer.getCreatedBy())
                .flatMap(userAccountService::findUsernameById)
                .orElse(null);

        return dealerMapper.toDetailResponse(dealer, loginLocked, salesName, createdBy);
    }

    @Override
    public void requireAssignedDealer(Long dealerId) {
        if (!isSales() || SecurityUtils.getCurrentDealerScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        checkDealerAccess(dealerId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Dealer requireActiveAssignedDealerForUpdate(Long dealerId) {
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(ResourceNotFoundException::new);

        requireAssignedDealer(dealerId);

        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return dealer;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CreatedAccountResponse<DealerCreatedResponse> createDealer(
            CreateDealerRequest request) {
        if (!isSales()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        String temporaryPassword = generateTemporaryPassword();

        Long salesUserId = currentUserId();
        DealerCreationResult result = new TransactionTemplate(transactionManager)
                .execute(status -> persistDealer(request, salesUserId, temporaryPassword));

        return new CreatedAccountResponse<>(
                result.dealer(),
                false,
                result.temporaryPassword());
    }

    @Override
    @Transactional
    public CreatedAccountResponse<DealerCreatedResponse> issueDealerTemporaryPassword(
            Long dealerId) {
        Dealer dealer = requireActiveAssignedDealerForUpdate(dealerId);
        String temporaryPassword = rotateTemporaryPassword(dealer.getHeadOfficeUser().getId());
        DealerCreatedResponse response = new DealerCreatedResponse(
                dealer.getId(), dealer.getDealerCode(), dealer.getEmail(), dealer.getStatus());
        return new CreatedAccountResponse<>(response, false, temporaryPassword);
    }

    @Override
    @Transactional
    public CreatedAccountResponse<BranchListItemResponse> issueBranchTemporaryPassword(
            Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(ResourceNotFoundException::new);

        requireActiveAssignedDealerForUpdate(branch.getDealer().getId());

        String temporaryPassword = rotateTemporaryPassword(branch.getUser().getId());
        return new CreatedAccountResponse<>(
                dealerMapper.toBranchListItemResponse(branch), false, temporaryPassword);
    }

    private String rotateTemporaryPassword(Long accountId) {
        User account = userRepository.findByIdForUpdate(accountId)
                .orElseThrow(ResourceNotFoundException::new);

        if (account.getStatus() != UserAccountStatus.ACTIVE
                || !account.isMustChangePassword()) {
            throw new AppException(ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        }

        String temporaryPassword = generateTemporaryPassword();
        account.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        account.setAuthValidAfter(DateTimeUtils.now().withNano(0).plusSeconds(1));
        return temporaryPassword;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CreatedAccountResponse<BranchListItemResponse> createBranch(CreateBranchRequest request) {
        if (!isSales() || SecurityUtils.getCurrentDealerScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        Long salesUserId = currentUserId();
        String temporaryPassword = generateTemporaryPassword();
        BranchCreationResult result = new TransactionTemplate(transactionManager)
                .execute(status -> persistBranch(request, salesUserId, temporaryPassword));

        return new CreatedAccountResponse<>(
                result.branch(),
                false,
                result.temporaryPassword());
    }

    @Override
    public DealerCreationDefaultsResponse getCreationDefaults() {
        if (!isSales()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return new DealerCreationDefaultsResponse(
                codeGeneratorService.previewTemporaryDealerCode(),
                systemParameterService.getRequiredDecimal(MIN_CREDIT_LIMIT),
                systemParameterService.getRequiredDecimal(DEFAULT_PAYMENT_TERM_DAYS).intValueExact(),
                systemParameterService.getRequiredDecimal(MAX_DISCOUNT_PERCENT));
    }

    @Override
    public List<BranchResponse> getBranches(Long dealerId) {
        Optional<Long> branchScope = SecurityUtils.getCurrentBranchScope();
        if (branchScope.isPresent()) {
            return branchRepository.findByIdAndDealerId(branchScope.get(), dealerId)
                    .filter(branch -> branch.getStatus() == ActiveStatus.ACTIVE)
                    .map(branch -> List.of(dealerMapper.toBranchResponse(branch)))
                    .orElseThrow(ResourceNotFoundException::new);
        }
        checkDealerAccess(dealerId);
        return branchRepository.findByDealerIdAndStatusOrderByBranchCodeAsc(dealerId, ActiveStatus.ACTIVE)
                .stream()
                .map(dealerMapper::toBranchResponse)
                .toList();
    }

    @Override
    public PageResponse<BranchListItemResponse> getBranchPage(BranchFilter filter, Pageable pageable) {
        Long dealerId = resolveBranchListDealerId(filter.getDealerId());
        Specification<Branch> spec = BranchSpecification.forDealer(dealerId)
                .and(BranchSpecification.keyword(filter.getKeyword()))
                .and(BranchSpecification.status(filter.getStatus()));

        return PageResponse.from(
                branchRepository.findAll(spec, toBranchPageable(pageable)),
                dealerMapper::toBranchListItemResponse);
    }

    @Override
    public BranchListItemResponse getBranchDetail(Long branchId) {
        return dealerMapper.toBranchListItemResponse(findHeadOfficeBranch(branchId));
    }

    @Override
    public BranchOrderSummaryResponse getBranchOrderSummary(Long branchId) {
        Branch branch = findHeadOfficeBranch(branchId);
        return rxOrderService.getBranchOrderSummary(branch.getDealer().getId(), branch.getId());
    }

    private Branch findHeadOfficeBranch(Long branchId) {
        if (!SecurityUtils.hasRole(RoleCode.DEALER.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        Long dealerId = resolveBranchListDealerId(null);
        return branchRepository.findByIdAndDealerId(branchId, dealerId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    /**
     * The dealer id in the principal is resolved from the user id on every request. The current
     * Sales in charge is added so the order form can send it back as salesEmployeeCode.
     */
    @Override
    @Transactional(readOnly = true)
    public DealerResponse getMyDealer() {
        Long dealerId = SecurityUtils.getCurrentDealerScope()
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
        DealerResponse response = dealerRepository.findById(dealerId)
                .map(dealerMapper::toResponse)
                .orElseThrow(ResourceNotFoundException::new);
        // PENDING: no Sales in charge (or an inactive one) leaves both fields null; the order is not blocked.
        salesAssignmentRepository.findCurrentActiveSales(dealerId).ifPresent(sales -> {
            response.setSalesEmployeeCode(sales.getEmployeeCode());
            response.setSalesName(sales.getFullName());
        });
        hideFromDealerAccount(response);
        return response;
    }

    private Long resolveBranchListDealerId(Long requestedDealerId) {
        if (SecurityUtils.hasRole(RoleCode.BRANCH.name())
                || SecurityUtils.getCurrentBranchScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        if (SecurityUtils.hasRole(RoleCode.DEALER.name())) {
            Long dealerId = SecurityUtils.getCurrentDealerScope()
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
            Dealer dealer = dealerRepository.findById(dealerId)
                    .orElseThrow(ResourceNotFoundException::new);
            if (dealer.getStatus() != DealerStatus.ACTIVE) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            return dealerId;
        }

        // Sales: assigned dealers only. Accountant / Director: any dealer, read only (Dealer Detail, Verify Dealer Code,
        // dealer approval request detail).
        if (!isSales() && !SecurityUtils.hasRole(RoleCode.ACCOUNTANT.name())
                && !SecurityUtils.hasRole(RoleCode.DIRECTOR.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (requestedDealerId == null) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        checkDealerAccess(requestedDealerId);
        return requestedDealerId;
    }

    private Pageable toBranchPageable(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String property = switch (order.getProperty()) {
                case "branchName" -> "name";
                case "deliveryAddress" -> "address";
                case "branchCode", "receiverName", "phone", "email", "status" -> order.getProperty();
                default -> throw new AppException(ErrorCode.BAD_REQUEST);
            };
            orders.add(order.withProperty(property));
        }

        if (orders.isEmpty()) {
            orders.add(Sort.Order.asc("branchCode"));
        }
        orders.add(Sort.Order.asc("id"));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    @Override
    @Transactional
    // UC-AC-14 has no reason field: the audit keeps the old and new code, with the reason when one is sent.
    @Auditable(action = AuditAction.VERIFY, entity = "Dealer", reasonArgument = 1, reasonRequired = false)
    public DealerResponse verifyDealerCode(Long id, VerifyDealerCodeRequest request) {
        Dealer dealer = dealerRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        // UC-AC-14 Exc 7.4: rejected by the Director meanwhile (MSG-CM-24). Pending approval can be verified.
        if (dealer.getStatus() == DealerStatus.REJECTED) {
            throw new AppException(ErrorCode.DEALER_REJECTED);
        }
        // UC-AC-14 precondition: only a provisional code is replaced; a Verified code is never changed here.
        if (dealer.getCodeStatus() != DealerCodeStatus.TO_VERIFY) {
            throw new AppException(ErrorCode.DEALER_CODE_VERIFIED);
        }
        if (!request.getVersion().equals(dealer.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        String officialCode = request.getOfficialCode().trim().toUpperCase(Locale.ROOT);
        if (dealerRepository.existsByDealerCodeIgnoreCaseAndIdNot(officialCode, id)) {
            throw new DuplicateResourceException("dealerCode", officialCode);
        }
        dealer.setDealerCode(officialCode);
        dealer.setCodeStatus(DealerCodeStatus.VERIFIED);
        // UC-AC-14 step 8: verified by, verified at.
        dealer.setVerifiedBy(userRepository.getReferenceById(currentUserId()));
        dealer.setVerifiedAt(DateTimeUtils.now());
        dealer.setUpdatedBy(currentUserId());
        return enrich(dealerRepository.saveAndFlush(dealer), true);
    }

    @Override
    public DealerResponse getDealer(Long id) {
        checkDealerAccess(id);
        Dealer dealer = dealerRepository.findById(id)
                .orElseThrow(ResourceNotFoundException::new);

        DealerResponse response = enrich(dealer, true);
        // UC-SL-02 and UC-AC-02 General tab: the Sales who created the dealer, for internal staff (not dealer accounts).
        if (SecurityUtils.getCurrentDealerScope().isEmpty() && dealer.getCreatedBy() != null) {
            employeeRepository.findByUserId(dealer.getCreatedBy())
                    .map(Employee::getFullName)
                    .ifPresent(response::setCreatedBy);
        }
        attachmentRepository.findFirstByDealerIdOrderByUploadedAtDesc(id)
                .ifPresent(license -> response.setBusinessLicenseUrl(license.getFileUrl()));
        hideFromDealerAccount(response);

        return response;
    }

    /**
     * A dealer account reads its own dealer without the discount (GBR-CM-08: dealer screens show retail prices only);
     * a Branch account also without the credit terms (GBR-DE-04). Internal staff keep every field.
     */
    private static void hideFromDealerAccount(DealerResponse response) {
        if (SecurityUtils.getCurrentDealerScope().isEmpty()) {
            return;
        }

        response.setDefaultDiscountPct(null);
        response.setDiscountNote(null);
        if (SecurityUtils.getCurrentBranchScope().isPresent()) {
            response.setCreditLimit(null);
            response.setPaymentTermDays(null);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DealerResponse getDealerByCode(String dealerCode) {
        if (!isSales() || SecurityUtils.getCurrentDealerScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (dealerCode == null || dealerCode.isBlank()) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Dealer dealer = dealerRepository.findByDealerCodeIgnoreCase(dealerCode.strip())
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedDealer(dealer.getId());

        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        }

        return dealerMapper.toResponse(dealer);
    }

    @Override
    public CreditStatusResponse getCreditStatus(Long id) {
        checkDealerAccess(id);
        boolean internal = SecurityUtils.getCurrentDealerScope().isEmpty();
        return creditCalculationService.calculate(id, internal);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "Dealer", reasonArgument = 1)
    public DealerResponse updateCreditTerms(Long id, UpdateCreditTermsRequest request) {
        Dealer dealer = dealerRepository.findByIdForUpdate(id).orElseThrow(ResourceNotFoundException::new);
        if (dealer.getStatus() != DealerStatus.ACTIVE) throw new AppException(ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        checkVersion(request.getVersion(), dealer.getVersion());
        BigDecimal min = parameter("MIN_CREDIT_LIMIT", BigDecimal.ZERO);
        BigDecimal max = parameter("MAX_CREDIT_LIMIT", BigDecimal.valueOf(1_000_000_000L));
        if (request.getCreditLimit().compareTo(min) < 0 || request.getCreditLimit().compareTo(max) > 0) {
            throw new AppException(ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        }
        String debtNote = request.getDebtNote() == null ? dealer.getDebtNote()
                : (request.getDebtNote().isBlank() ? null : request.getDebtNote().trim());
        boolean unchanged = request.getCreditLimit().compareTo(dealer.getCreditLimit()) == 0
                && java.util.Objects.equals(request.getPaymentTermDays(), dealer.getPaymentTermDays())
                && java.util.Objects.equals(debtNote, dealer.getDebtNote());
        if (unchanged) throw new AppException(ErrorCode.NO_CHANGES);
        boolean limitRaised = request.getCreditLimit().compareTo(dealer.getCreditLimit()) > 0;
        dealer.setCreditLimit(request.getCreditLimit());
        dealer.setPaymentTermDays(request.getPaymentTermDays());
        dealer.setDebtNote(debtNote);
        dealer.setUpdatedBy(currentUserId());
        Dealer saved = dealerRepository.saveAndFlush(dealer);
        // GBR-AC-16, UC-AC-03 step 7.1: a higher limit may cover held orders of this dealer.
        List<String> released = limitRaised
                ? creditCalculationService.releaseHeldOrders(id).stream().map(RxOrder::getOrderCode).toList()
                : List.of();
        DealerResponse response = enrich(saved, true);
        response.setReleasedOrderCodes(released);
        return response;
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.ASSIGN, entity = "SalesAssignment", reasonArgument = 1)
    public DealerResponse reassignSales(Long id, ReassignSalesRequest request) {
        Dealer dealer = dealerRepository.findByIdForUpdate(id).orElseThrow(ResourceNotFoundException::new);
        if (dealer.getStatus() != DealerStatus.ACTIVE && dealer.getStatus() != DealerStatus.PENDING_APPROVAL) {
            throw new AppException(ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        }
        checkVersion(request.getVersion(), dealer.getVersion());
        // The dealer row is locked: the assignment read here is the current one for the rest of this transaction.
        SalesAssignment current = salesAssignmentRepository.findFirstByDealerIdAndEndAtIsNull(id).orElse(null);
        if (!Objects.equals(current == null ? null : current.getId(), request.getCurrentAssignmentId())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        if (!employeeRepository.isActiveSales(request.getSalesEmployeeId())) {
            throw new AppException(ErrorCode.INVALID_SALES_EMPLOYEE);
        }
        if (current != null && current.getSalesEmployee().getId().equals(request.getSalesEmployeeId())) {
            throw new AppException(ErrorCode.NO_CHANGES);
        }
        LocalDateTime now = LocalDateTime.now();
        if (current != null) {
            current.setEndAt(now);
            salesAssignmentRepository.save(current);
        }
        Employee sales = employeeRepository.findById(request.getSalesEmployeeId())
                .orElseThrow(ResourceNotFoundException::new);
        salesAssignmentRepository.save(SalesAssignment.builder().dealer(dealer).salesEmployee(sales)
                .startAt(now).reason(request.getReason().trim())
                .assignedBy(userRepository.getReferenceById(currentUserId())).build());
        dealer.setUpdatedBy(currentUserId());
        dealerRepository.saveAndFlush(dealer);
        return enrich(dealer, true);
    }

    private DealerResponse enrich(Dealer dealer, boolean includeHistory) {
        Long dealerId = dealer.getId();
        return enrich(
                dealer,
                includeHistory,
                creditCalculationService.calculate(dealerId, false),
                branchRepository.countByDealerId(dealerId),
                salesAssignmentRepository.findCurrentActiveSales(dealerId).orElse(null));
    }

    private DealerResponse enrich(
            Dealer dealer,
            boolean includeHistory,
            CreditStatusResponse credit,
            long branchCount,
            Employee sales) {
        DealerResponse response = dealerMapper.toResponse(dealer);
        // UC-AC-02 Credit tab (debt note included): the Accountant, and the Director read only; not Sales or dealers.
        boolean canReadDebtNote = SecurityUtils.hasAuthority("DEALER_FINANCE_MANAGE")
                || SecurityUtils.hasRole(RoleCode.DIRECTOR.name());
        if (includeHistory && canReadDebtNote) {
            response.setDebtNote(dealer.getDebtNote());
        }
        response.setCurrentDebt(credit.currentDebt());
        response.setOpenOrders(credit.openOrders());
        response.setCreditUsed(credit.creditUsed());
        response.setAvailableCredit(credit.availableCredit());
        response.setPrepayment(credit.prepayment());
        response.setPendingPayments(credit.pendingPayments());
        response.setOverdueCount(credit.overdueCount());
        response.setOverdueAmount(credit.overdueAmount());
        response.setDueSoonCount(credit.dueSoonCount());
        response.setDueSoonAmount(credit.dueSoonAmount());
        response.setCreditStatus(credit.status());
        response.setBranchCount(branchCount);
        if (sales != null) {
            response.setSalesEmployeeId(sales.getId());
            response.setSalesEmployeeCode(sales.getEmployeeCode());
            response.setSalesName(sales.getFullName());
        }
        if (includeHistory) {
            List<SalesAssignment> assignments = salesAssignmentRepository.findHistoryByDealerId(dealer.getId());
            response.setSalesAssignments(assignments.stream()
                    .map(sa -> new DealerResponse.SalesAssignmentResponse(sa.getSalesEmployee().getId(),
                            sa.getSalesEmployee().getEmployeeCode(), sa.getSalesEmployee().getFullName(),
                            sa.getStartAt(), sa.getEndAt(), sa.getReason(),
                            sa.getAssignedBy() == null ? null : sa.getAssignedBy().getUsername(), sa.getId()))
                    .toList());
            // UC-AC-02: one History list with the Sales reassignments and the other changes, newest first.
            response.setHistory(java.util.stream.Stream.concat(
                            dealerAuditHistoryReader.read(dealer.getId()).stream()
                                    .filter(item -> canReadDebtNote || !"debtNote".equals(item.field())),
                            DealerAuditHistoryReader.salesReassignments(assignments).stream())
                    .sorted(java.util.Comparator.comparing(DealerResponse.HistoryEntry::at,
                            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                    .toList());
        }
        return response;
    }

    private BigDecimal parameter(String key, BigDecimal fallback) {
        return systemParameterRepository.findByParamKey(key).map(p -> {
            try { return new BigDecimal(p.getParamValue()); }
            catch (NumberFormatException ex) { return fallback; }
        }).orElse(fallback);
    }

    private void checkVersion(Integer requested, Integer actual) {
        if (!requested.equals(actual)) throw new AppException(ErrorCode.STALE_DATA);
    }

    /** A dealer outside the caller's scope is reported as not found (MSG-CM-24). */
    private void checkDealerAccess(Long dealerId) {
        Optional<Long> dealerScope = SecurityUtils.getCurrentDealerScope();
        boolean allowed;
        if (dealerScope.isPresent()) {
            allowed = dealerScope.get().equals(dealerId);
        } else if (isSales()) {
            allowed = salesAssignmentRepository
                    .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, currentUserId());
        } else {
            allowed = dealerRepository.existsById(dealerId);
        }
        if (!allowed) {
            throw new ResourceNotFoundException();
        }
    }

    /** Allocates the next branch code while the caller holds the dealer lock. */
    private String nextBranchCode(Long dealerId) {
        int highestNumber = 0;
        for (String code : branchRepository.findBranchCodesByDealerId(dealerId)) {
            var matcher = BRANCH_CODE_PATTERN.matcher(code);
            if (matcher.matches()) {
                highestNumber = Math.max(highestNumber, Integer.parseInt(matcher.group(1)));
            }
        }

        if (highestNumber >= 9_999_999) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }

        return String.format(Locale.ROOT, "CN-%02d", highestNumber + 1);
    }

    private BranchCreationResult persistBranch(
            CreateBranchRequest request, Long salesUserId, String temporaryPassword) {
        Long dealerId = request.getDealerId();
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(ResourceNotFoundException::new);

        try {
            requireAssignedDealer(dealerId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        boolean pendingApproval = dealer.getStatus() == DealerStatus.PENDING_APPROVAL;
        if (!pendingApproval && dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.DEALER_STATUS_NOT_ALLOWED);
        }

        String name = request.getBranchName().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String phone = request.getPhone().trim();
        validateUniqueBranchFields(dealerId, name, email);

        String branchCode = nextBranchCode(dealerId);
        String username = "branch-" + dealerId + "-" + branchCode;
        User account = userAccountService.createBranchAccount(
                username, email, phone, temporaryPassword, pendingApproval, salesUserId);

        Branch branch = branchRepository.save(Branch.builder()
                .dealer(dealer)
                .branchCode(branchCode)
                .name(name)
                .address(request.getDeliveryAddress().trim())
                .receiverName(request.getReceiverName().trim())
                .phone(phone)
                .email(email)
                .user(account)
                .status(ActiveStatus.ACTIVE)
                .createdBy(salesUserId)
                .build());

        return new BranchCreationResult(
                dealerMapper.toBranchListItemResponse(branch),
                pendingApproval ? null : temporaryPassword);
    }

    private void validateUniqueBranchFields(Long dealerId, String name, String email) {
        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();
        if (branchRepository.existsByDealerIdAndNameIgnoreCase(dealerId, name)) {
            errors.add(duplicateField("branchName", "Branch name", name));
        }
        if (userAccountService.existsByEmail(email)) {
            errors.add(duplicateField("email", "Email", email));
        }
        if (!errors.isEmpty()) {
            throw AppException.withFieldErrors(
                    ErrorCode.DUPLICATE_RESOURCE, errors, "Branch data", "");
        }
    }

    private record BranchCreationResult(
            BranchListItemResponse branch, String temporaryPassword) {

        @Override
        public String toString() {
            return "BranchCreationResult[temporaryPassword=redacted]";
        }
    }

    private String generateTemporaryPassword() {
        byte[] randomBytes = new byte[24];
        PASSWORD_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private DealerCreationResult persistDealer(
            CreateDealerRequest request, Long salesUserId, String temporaryPassword) {
        String taxCode = request.getTaxCode().trim();
        String phone = request.getPhone().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        validateUniqueDealerFields(taxCode, phone, email);

        String dealerCode = codeGeneratorService.generateTemporaryDealerCode();

        Employee sales = userAccountService.findActiveEmployeeByUserId(salesUserId)
                .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));

        BigDecimal maxDiscount = systemParameterService.getRequiredDecimal(MAX_DISCOUNT_PERCENT);
        boolean pendingApproval = request.getDiscountPercent().compareTo(maxDiscount) > 0;
        String approvalReason = request.getOverMaxReason();

        if (pendingApproval && (approvalReason == null || approvalReason.isBlank())) {
            throw new AppException(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED, maxDiscount);
        }

        User headOffice = userAccountService.createDealerHeadOfficeAccount(
                dealerCode, email, phone, temporaryPassword, pendingApproval, salesUserId);

        Dealer dealer = dealerRepository.save(Dealer.builder()
                .dealerCode(dealerCode)
                .codeStatus(DealerCodeStatus.TO_VERIFY)
                .name(request.getDealerName().trim())
                .taxCode(taxCode)
                .address(request.getAddress().trim())
                .contactPerson(request.getContactPerson().trim())
                .phone(phone)
                .email(email)
                .defaultDiscountPct(request.getDiscountPercent())
                .creditLimit(systemParameterService.getRequiredDecimal(MIN_CREDIT_LIMIT))
                .status(pendingApproval ? DealerStatus.PENDING_APPROVAL : DealerStatus.ACTIVE)
                .headOfficeUser(headOffice)
                .createdBy(salesUserId)
                .build());

        salesAssignmentRepository.save(SalesAssignment.builder()
                .dealer(dealer)
                .salesEmployee(sales)
                .startAt(DateTimeUtils.now())
                .assignedBy(sales.getUser())
                .build());

        if (pendingApproval) {
            approvalRequestService.requestNewDealerTerms(
                    dealer, request.getDiscountPercent(), maxDiscount,
                    approvalReason.trim(), sales.getUser());
        }

        DealerCreatedResponse response = new DealerCreatedResponse(
                dealer.getId(), dealer.getDealerCode(), dealer.getEmail(), dealer.getStatus());

        if (pendingApproval) {
            return new DealerCreationResult(response, null);
        }

        return new DealerCreationResult(response, temporaryPassword);
    }

    private record DealerCreationResult(DealerCreatedResponse dealer, String temporaryPassword) {

        @Override
        public String toString() {
            return "DealerCreationResult[temporaryPassword=redacted]";
        }
    }

    private void validateUniqueDealerFields(String taxCode, String phone, String email) {
        var dealerByTaxCode = dealerRepository.findByTaxCode(taxCode);
        var dealerByPhone = dealerRepository.findFirstByPhoneOrderByIdAsc(phone);
        var accountByEmail = userRepository.findByEmailIgnoreCase(email);

        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();
        if (dealerByTaxCode.isPresent()) {
            errors.add(duplicateField("taxCode", "Tax code", taxCode));
        }
        if (dealerByPhone.isPresent()) {
            errors.add(duplicateField("phone", "Phone", phone));
        }
        if (accountByEmail.isPresent()) {
            errors.add(duplicateField("email", "Email", email));
        }

        if (errors.isEmpty()) {
            return;
        }

        var existingDealer = dealerByTaxCode
                .or(() -> dealerByPhone)
                .or(() -> accountByEmail.flatMap(
                        account -> dealerRepository.findByHeadOfficeUserId(account.getId())));

        if (existingDealer.isPresent()) {
            throw AppException.withFieldErrors(
                    ErrorCode.SIMILAR_DEALER, errors, existingDealer.get().getDealerCode());
        }

        throw AppException.withFieldErrors(
                ErrorCode.DUPLICATE_RESOURCE, errors, "Email", email);
    }

    private ErrorResponse.FieldViolation duplicateField(String field, String label, String value) {
        String message = messageSource.getMessage(
                ErrorCode.DUPLICATE_RESOURCE.getCode(),
                new Object[]{label, value},
                LocaleContextHolder.getLocale());
        return new ErrorResponse.FieldViolation(field, message);
    }

    private boolean isSales() {
        return SecurityUtils.hasRole(RoleCode.SALES.name());
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
