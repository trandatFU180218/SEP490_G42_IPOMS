package vn.ipoms.service.approval.impl;

import vn.ipoms.dto.request.approval.CreateCreditLimitRequest;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.service.common.CodeGeneratorService;
import org.springframework.transaction.annotation.Isolation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.approval.ApproveCreditRequest;
import vn.ipoms.dto.request.approval.CreditRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.response.approval.CreditRequestResponse;
import vn.ipoms.dto.response.approval.CreditRequestPageResponse;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.approval.CreditRequestSpecification;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.approval.CreditRequestService;
import vn.ipoms.service.approval.StaleRequestCloser;
import vn.ipoms.service.finance.CreditCalculationService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CreditRequestServiceImpl implements CreditRequestService {

    private final CreditRequestRepository creditRequestRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final DealerRepository dealerRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final CreditCalculationService creditCalculationService;
    private final RxOrderRepository rxOrderRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final UserRepository userRepository;
    private final SystemParameterRepository systemParameterRepository;
    private final StaleRequestCloser staleRequestCloser;
    private final AttachmentRepository attachmentRepository;

    private final CodeGeneratorService codeGeneratorService;
    private static final java.util.Set<String> SORTABLE = java.util.Set.of(
            "requestCode", "requestType", "dealer.name", "requestedAt", "status");
    private final vn.ipoms.repository.account.EmployeeRepository employeeRepository;
    private final vn.ipoms.infrastructure.storage.FileStorageService fileStorageService;

    /** Media types served back for an attachment; anything else is not exposed. */
    private static final java.util.Set<String> ATTACHMENT_MEDIA_TYPES = java.util.Set.of(
            "image/jpeg", "image/png", "application/pdf");

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreditRequestResponse createCreditLimitRequest(CreateCreditLimitRequest input) {
        Long userId = currentUserId();
        var dealer = dealerRepository.findByIdForUpdate(input.dealerId())
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedSales(dealer.getId(), userId);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.DEALER_NOT_ACTIVE);
        }

        BigDecimal maximum = parameter("MAX_CREDIT_LIMIT", BigDecimal.valueOf(500_000_000L));
        if (input.proposedLimit().compareTo(dealer.getCreditLimit()) <= 0
                || input.proposedLimit().compareTo(maximum) > 0) {
            throw new AppException(ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        }
        if (creditRequestRepository.existsByDealerIdAndRequestTypeAndStatus(
                dealer.getId(), CreditRequestType.RAISE_LIMIT, ApprovalStatus.PENDING)) {
            throw new AppException(ErrorCode.CREDIT_REQUEST_PENDING);
        }

        var credit = creditCalculationService.calculate(dealer.getId(), false);
        var request = CreditRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.CR))
                .dealer(dealer)
                .requestType(CreditRequestType.RAISE_LIMIT)
                .proposedLimit(input.proposedLimit())
                .snapCreditLimit(credit.creditLimit())
                .snapCurrentDebt(credit.currentDebt())
                .snapOpenOrders(credit.openOrders())
                .snapCreditUsed(credit.creditUsed())
                .snapOverdueCount(credit.overdueCount())
                .snapOverdueAmount(credit.overdueAmount())
                .reason(input.reason().strip())
                .status(ApprovalStatus.PENDING)
                .requestedBy(userRepository.getReferenceById(userId))
                .build();
        return toResponse(creditRequestRepository.saveAndFlush(request), true);
    }

    private void requireAssignedSales(Long dealerId, Long userId) {
        if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(
                dealerId, userId)) {
            throw new ResourceNotFoundException();
        }
    }

    @Override
    public CreditRequestPageResponse getRequests(CreditRequestFilter filter, Pageable pageable) {
        // UC-AC-05: sortable columns of the Credit Request List (code, type, dealer, requested at, status).
        vn.ipoms.util.SortRules.allowOnly(pageable, SORTABLE);
        Specification<CreditRequest> spec = applySalesScope(CreditRequestSpecification.from(filter));
        var page = PageResponse.from(creditRequestRepository.findAll(spec, pageable),
                request -> toResponse(request, false));
        CreditRequestFilter pendingFilter = copyForPendingSummary(filter);
        Specification<CreditRequest> pendingSpec = applySalesScope(
                CreditRequestSpecification.from(pendingFilter));
        List<CreditRequest> pending = creditRequestRepository.findAll(pendingSpec);
        List<CreditRequestPageResponse.PendingByType> counts = new ArrayList<>();
        for (CreditRequestType type : CreditRequestType.values()) {
            counts.add(new CreditRequestPageResponse.PendingByType(type,
                    pending.stream().filter(request -> request.getRequestType() == type).count()));
        }
        return CreditRequestPageResponse.of(page, counts);
    }

    /**
     * Read scope of credit requests (Permission Matrix "Credit request | View", GBR-SL-33): the Accountant and the
     * Director see every dealer, a Sales only the dealers currently assigned to them, any other role is refused.
     */
    private boolean salesScoped() {
        if (SecurityUtils.hasRole("ACCOUNTANT") || SecurityUtils.hasRole("DIRECTOR")) return false;
        if (SecurityUtils.hasRole("SALES")) return true;
        throw new AppException(ErrorCode.FORBIDDEN);
    }

    private Specification<CreditRequest> applySalesScope(Specification<CreditRequest> spec) {
        if (salesScoped()) {
            Long userId = currentUserId();
            spec = spec.and((root, query, cb) -> {
                var sub = query.subquery(Long.class);
                var assignment = sub.from(vn.ipoms.entity.dealer.SalesAssignment.class);
                sub.select(assignment.get("id")).where(
                        cb.equal(assignment.get("dealer"), root.get("dealer")),
                        cb.equal(assignment.get("salesEmployee").get("user").get("id"), userId),
                        cb.isNull(assignment.get("endAt")));
                return cb.exists(sub);
            });
        }
        return spec;
    }

    private CreditRequestFilter copyForPendingSummary(CreditRequestFilter source) {
        CreditRequestFilter copy = new CreditRequestFilter();
        copy.setDealerId(source.getDealerId());
        copy.setStatus(ApprovalStatus.PENDING);
        copy.setSalesEmployeeId(source.getSalesEmployeeId());
        copy.setFromDate(source.getFromDate());
        copy.setToDate(source.getToDate());
        copy.setKeyword(source.getKeyword());
        return copy;
    }

    @Override
    public CreditRequestResponse getRequest(Long id) {
        boolean scoped = salesScoped();
        CreditRequest request = creditRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (scoped) requireAssignedSales(request.getDealer().getId(), currentUserId());
        return toResponse(request, true);
    }

    @Override
    public AttachmentContent loadAttachment(Long id, Long fileId) {
        // Same scope as the detail (Accountant, Director, assigned Sales); a dealer account is refused (403).
        boolean scoped = salesScoped();
        CreditRequest request = creditRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (scoped) requireAssignedSales(request.getDealer().getId(), currentUserId());
        var file = attachmentRepository.findByIdAndCreditRequestId(fileId, request.getId())
                .orElseThrow(ResourceNotFoundException::new);
        String mediaType = file.getMimeType();
        if (mediaType == null || !ATTACHMENT_MEDIA_TYPES.contains(mediaType.toLowerCase(java.util.Locale.ROOT))) {
            throw new ResourceNotFoundException();
        }
        return new AttachmentContent(fileStorageService.load(file.getFileUrl()), file.getFileName(), mediaType);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.APPROVE, entity = "CreditRequest", reasonArgument = 1)
    public CreditRequestResponse approve(Long id, ApproveCreditRequest input) {
        CreditRequest request = creditRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        checkPendingAndVersion(request, input.getVersion());
        List<String> releasedOrderCodes = List.of();
        if (request.getRequestType() == CreditRequestType.RELEASE_HELD_ORDER) {
            var order = request.getRxOrder();
            if (order == null || !order.isHoldCredit()
                    || order.getOrderStatus().getId().equals(OrderStatusCode.CANCELLED.getId())
                    || order.getOrderStatus().getId().equals(OrderStatusCode.RETURNED.getId())) {
                throw orderNoLongerHeld(request);
            }
            order.setHoldCredit(false);
            rxOrderRepository.save(order);
        } else {
            BigDecimal approved = input.getApprovedLimit() == null
                    ? request.getProposedLimit() : input.getApprovedLimit();
            BigDecimal min = parameter("MIN_CREDIT_LIMIT", BigDecimal.ZERO);
            BigDecimal max = parameter("MAX_CREDIT_LIMIT", BigDecimal.valueOf(500_000_000L));
            if (approved == null || approved.compareTo(min) < 0 || approved.compareTo(max) > 0) {
                throw new AppException(ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
            }
            var dealer = dealerRepository.findByIdForUpdate(request.getDealer().getId())
                    .orElseThrow(ResourceNotFoundException::new);
            // GBR-AC-04: the limit changes only for an Active dealer (MSG-CM-24); the request stays pending.
            if (dealer.getStatus() != DealerStatus.ACTIVE) {
                throw new AppException(ErrorCode.CREDIT_REQUEST_DEALER_NOT_ACTIVE);
            }
            dealer.setCreditLimit(approved);
            dealer.setUpdatedBy(currentUserId());
            request.setApprovedLimit(approved);
            dealerRepository.save(dealer);
            // GBR-AC-16: the new limit may cover held orders of this dealer; returned for MSG-AC-42.
            releasedOrderCodes = creditCalculationService.releaseHeldOrders(dealer.getId()).stream()
                    .map(vn.ipoms.entity.order.RxOrder::getOrderCode).toList();
        }
        request.setStatus(ApprovalStatus.APPROVED);
        request.setDecisionNote(input.getNote());
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        return toResponse(creditRequestRepository.saveAndFlush(request), true).toBuilder()
                .releasedOrderCodes(releasedOrderCodes).build();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.REJECT, entity = "CreditRequest", reasonArgument = 1)
    public CreditRequestResponse reject(Long id, RejectRequest input) {
        CreditRequest request = creditRequestRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        checkPendingAndVersion(request, input.getVersion());
        if (request.getRequestType() == CreditRequestType.RELEASE_HELD_ORDER) {
            var order = request.getRxOrder();
            if (order == null || !order.isHoldCredit()) {
                throw orderNoLongerHeld(request);
            }
            order.setHoldCredit(false);
            order.setHoldDiscount(false);
            order.setHoldReason(null);
            orderStateMachineService.transition(order.getId(), OrderStatusCode.RETURNED,
                    input.getReason(), currentUserId());
            approvalRequestRepository.findByRxOrderIdAndStatus(order.getId(), ApprovalStatus.PENDING)
                    .forEach(approval -> approval.setStatus(ApprovalStatus.CLOSED));
        }
        request.setStatus(ApprovalStatus.REJECTED);
        request.setDecisionNote(input.getReason());
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(userRepository.getReferenceById(currentUserId()));
        return toResponse(creditRequestRepository.saveAndFlush(request), true);
    }

    private CreditRequestResponse toResponse(CreditRequest request, boolean includeDetail) {
        var dealer = request.getDealer();
        var order = request.getRxOrder();
        var currentCredit = creditCalculationService.calculate(dealer.getId(), false);
        String salesName = salesName(request);
        List<String> holdReasons = order == null ? List.of() : java.util.stream.Stream.of(
                        order.isHoldCredit() ? "OVER_LIMIT" : null,
                        order.isHoldDiscount() ? "DISCOUNT" : null)
                .filter(java.util.Objects::nonNull).toList();
        long pairCount = order == null ? 0 : order.getItems().stream()
                .filter(item -> item.getPairType() == PairType.PAIR)
                .mapToLong(item -> item.getQuantity()).sum();
        boolean closed = request.getStatus() == ApprovalStatus.CLOSED;
        return CreditRequestResponse.builder()
                .id(request.getId()).requestCode(request.getRequestCode())
                .type(request.getRequestType()).status(request.getStatus())
                .dealer(new CreditRequestResponse.DealerRef(dealer.getId(), dealer.getDealerCode(), dealer.getName()))
                .heldOrder(order == null ? null : new CreditRequestResponse.OrderRef(order.getId(),
                        order.getOrderCode(), order.getTotalAmount(), order.isHoldCredit(),
                        order.isHoldDiscount(), order.getOrderStatus().getCode(), holdReasons,
                        order.getBranch() == null ? null : order.getBranch().getName(),
                        order.getSubmittedAt(), pairCount))
                .proposedLimit(request.getProposedLimit()).approvedLimit(request.getApprovedLimit())
                .snapshot(new CreditRequestResponse.Snapshot(request.getSnapCreditLimit(),
                        request.getSnapCurrentDebt(), request.getSnapOpenOrders(),
                        request.getSnapCreditUsed(),
                        request.getSnapCreditLimit().subtract(request.getSnapCreditUsed()),
                        request.getSnapOverdueCount(), request.getSnapOverdueAmount()))
                .current(includeDetail ? snapshot(currentCredit) : null)
                .pendingPayments(includeDetail ? currentCredit.pendingPayments() : null)
                .attachments(includeDetail ? attachmentRepository
                        .findByCreditRequestIdOrderByUploadedAtAsc(request.getId()).stream()
                        .map(file -> new CreditRequestResponse.AttachmentRef(file.getId(), file.getFileName(),
                                file.getMimeType(), file.getFileSize(), file.getUploadedAt(),
                                // Download path; the storage path on the server is never sent (UC-AC-06).
                                vn.ipoms.util.AppConstants.API_V1 + "/credit-requests/" + request.getId()
                                        + "/attachments/" + file.getId()))
                        .toList() : List.of())
                .reason(request.getReason()).requestedBy(user(request.getRequestedBy()))
                .requestedAt(request.getRequestedAt()).decidedBy(user(request.getDecidedBy()))
                .decidedAt(request.getDecidedAt())
                .decisionNote(closed ? null : request.getDecisionNote())
                .closedReason(closed ? request.getDecisionNote() : null)
                .salesName(salesName).dealerOverdue(currentCredit.overdueCount() > 0)
                .recentDecisions(includeDetail ? recent(dealer.getId(), request.getId()) : List.of())
                .version(request.getVersion()).build();
    }

    /**
     * UC-AC-05 column Sales (GBR-AC-05: a credit request keeps the Sales who recorded it): the Sales in charge of the held
     * order for RELEASE_HELD_ORDER, the Sales who requested it for RAISE_LIMIT. Same value as the Sales filter.
     */
    private String salesName(CreditRequest request) {
        if (request.getRequestType() == CreditRequestType.RELEASE_HELD_ORDER) {
            var order = request.getRxOrder();
            return order == null || order.getSalesEmployee() == null ? null : order.getSalesEmployee().getFullName();
        }
        var requester = request.getRequestedBy();
        return requester == null ? null : employeeRepository.findByUserId(requester.getId())
                .map(employee -> employee.getFullName()).orElse(requester.getUsername());
    }

    private CreditRequestResponse.Snapshot snapshot(vn.ipoms.dto.response.dealer.CreditStatusResponse credit) {
        return new CreditRequestResponse.Snapshot(credit.creditLimit(), credit.currentDebt(),
                credit.openOrders(), credit.creditUsed(), credit.availableCredit(),
                credit.overdueCount(), credit.overdueAmount());
    }

    private List<CreditRequestResponse.RecentDecision> recent(Long dealerId, Long excludedId) {
        CreditRequestFilter filter = new CreditRequestFilter();
        filter.setDealerId(dealerId);
        return creditRequestRepository.findAll(CreditRequestSpecification.from(filter), PageRequest.of(0, 6,
                        Sort.by(Sort.Direction.DESC, "requestedAt"))).stream()
                .filter(item -> !item.getId().equals(excludedId)).limit(5)
                .map(item -> new CreditRequestResponse.RecentDecision(item.getId(), item.getRequestCode(),
                        item.getRequestType(), item.getStatus(), item.getRequestedAt(),
                        item.getDecidedBy() == null ? null : item.getDecidedBy().getUsername(),
                        item.getDecidedAt(), item.getDecisionNote())).toList();
    }

    private CreditRequestResponse.UserRef user(vn.ipoms.entity.account.User user) {
        return user == null ? null : new CreditRequestResponse.UserRef(user.getId(), user.getUsername());
    }

    /**
     * UC-AC-07 Exc 5.1 first: a request decided (or closed by the system) since the screen opened also has a new
     * version, and must answer MSG-AC-22, not the generic stale-data error.
     */
    private void checkPendingAndVersion(CreditRequest request, Integer version) {
        // UC-AC-07 Exc 5.2: Closed by the system (order cancelled, recalled or returned, or released automatically by
        // GBR-AC-16) is "no longer on hold" (MSG-AC-24); only Approved / Rejected by someone is MSG-AC-22.
        if (request.getStatus() == ApprovalStatus.CLOSED) {
            var order = request.getRxOrder();
            throw new AppException(ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD,
                    order == null ? "" : order.getOrderCode(),
                    order == null ? "" : order.getOrderStatus().getName());
        }
        if (request.getStatus() != ApprovalStatus.PENDING) {
            var decidedBy = request.getDecidedBy();
            throw new AppException(ErrorCode.CREDIT_REQUEST_ALREADY_DECIDED, "credit request",
                    request.getStatus().name().toLowerCase(java.util.Locale.ROOT),
                    decidedBy == null ? "System" : decidedBy.getUsername(),
                    request.getDecidedAt() == null ? "" : request.getDecidedAt().toString());
        }
        if (!version.equals(request.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
    }

    /** UC-AC-07 Exc 5.2: the held order is no longer on hold; the request is closed in its own transaction (MSG-AC-24). */
    private AppException orderNoLongerHeld(CreditRequest request) {
        staleRequestCloser.closeCreditRequest(request.getId());
        var order = request.getRxOrder();
        return new AppException(ErrorCode.CREDIT_REQUEST_ORDER_NOT_HELD,
                order == null ? "" : order.getOrderCode(),
                order == null ? "" : order.getOrderStatus().getName());
    }

    private BigDecimal parameter(String key, BigDecimal fallback) {
        return systemParameterRepository.findByParamKey(key).map(p -> {
            try { return new BigDecimal(p.getParamValue()); }
            catch (NumberFormatException ex) { return fallback; }
        }).orElse(fallback);
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
