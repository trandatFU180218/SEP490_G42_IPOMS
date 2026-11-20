package vn.ipoms.service.dealer.impl;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.BranchSpecification;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.DealerSpecification;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.AccountSetupService;
import vn.ipoms.service.account.UserAccountService;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;
import vn.ipoms.service.dealer.DealerService;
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
    private final AccountSetupService accountSetupService;
    private final EmailService emailService;
    private final PlatformTransactionManager transactionManager;

    @Value("${app.account-setup.url:http://localhost:5173/setup-password}")
    private String accountSetupUrl;

    @Override
    public PageResponse<DealerResponse> getDealers(DealerFilter filter, Pageable pageable) {
        // Dealer and branch accounts read their own dealer through GET /dealers/me.
        if (SecurityUtils.getCurrentDealerScope().isPresent()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        Specification<Dealer> spec = Specification.where(DealerSpecification.keyword(filter.getKeyword()))
                .and(DealerSpecification.status(filter.getStatus()));
        if (isSales()) {
            spec = spec.and(DealerSpecification.assignedToSalesUser(currentUserId()));
        }
        Page<Dealer> dealers = dealerRepository.findAll(spec, pageable);
        if (dealers.isEmpty()) {
            return PageResponse.from(dealers, dealerMapper::toResponse);
        }

        List<Long> dealerIds = dealers.getContent().stream()
                .map(Dealer::getId)
                .toList();
        Map<Long, Long> branchCounts = branchRepository.countBranchesByDealerIds(dealerIds)
                .stream()
                .collect(Collectors.toMap(
                        BranchRepository.DealerBranchCount::getDealerId,
                        BranchRepository.DealerBranchCount::getBranchCount));

        Map<Long, BigDecimal> creditUsedByDealer = rxOrderService.getDealerCreditUsedByIds(dealerIds);

        return PageResponse.from(dealers, dealer -> {
            DealerResponse response = dealerMapper.toResponse(dealer);
            response.setBranchCount(branchCounts.getOrDefault(dealer.getId(), 0L));
            response.setCreditUsed(creditUsedByDealer.getOrDefault(dealer.getId(), BigDecimal.ZERO));
            return response;
        });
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

        byte[] randomBytes = new byte[24];
        PASSWORD_RANDOM.nextBytes(randomBytes);
        String temporaryPassword = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        Long salesUserId = currentUserId();
        DealerCreationResult result = new TransactionTemplate(transactionManager)
                .execute(status -> persistDealer(request, salesUserId, temporaryPassword));

        boolean emailSent = result.setupLink() != null && emailService.sendAndReport(
                result.dealer().email(),
                "Đặt mật khẩu tài khoản đại lý IPOMS",
                "Mở đường dẫn sau để đặt mật khẩu tài khoản IPOMS:\n" + result.setupLink(),
                false);

        return new CreatedAccountResponse<>(result.dealer(), emailSent);
    }

    @Override
    public DealerCreationDefaultsResponse getCreationDefaults() {
        if (!isSales()) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return new DealerCreationDefaultsResponse(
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

        if (!isSales()) {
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

    private DealerCreationResult persistDealer(
            CreateDealerRequest request, Long salesUserId, String temporaryPassword) {
        String dealerCode = codeGeneratorService.generateTemporaryDealerCode();
        String taxCode = request.getTaxCode().trim();
        String phone = request.getPhone().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        validateUniqueDealerFields(taxCode, phone, email);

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

        String token = accountSetupService.issueSetupToken(headOffice.getId());
        String setupLink = UriComponentsBuilder.fromUriString(accountSetupUrl)
                .fragment("token=" + token)
                .build()
                .toUriString();

        return new DealerCreationResult(response, setupLink);
    }

    private record DealerCreationResult(DealerCreatedResponse dealer, String setupLink) {

        @Override
        public String toString() {
            return "DealerCreationResult[setupLink=redacted]";
        }
    }

    private void validateUniqueDealerFields(String taxCode, String phone, String email) {
        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();

        if (dealerRepository.existsByTaxCode(taxCode)) {
            errors.add(duplicateField("taxCode", "Tax code", taxCode));
        }
        if (dealerRepository.existsByPhone(phone)) {
            errors.add(duplicateField("phone", "Phone number", phone));
        }
        if (userAccountService.existsByEmail(email)) {
            errors.add(duplicateField("email", "Email", email));
        }

        if (!errors.isEmpty()) {
            throw AppException.withFieldErrors(
                    ErrorCode.DUPLICATE_RESOURCE, errors, "Dealer data", "");
        }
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
