package vn.ipoms.service.approval.impl;

import vn.ipoms.dto.request.approval.CreateDealerDiscountRequest;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.service.common.SystemParameterService;
import org.springframework.transaction.annotation.Isolation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.approval.ApprovalRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.request.approval.ReviewApprovalRequest;
import vn.ipoms.dto.response.approval.ApprovalRequestResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestPageResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.entity.enums.WarrantyPriceType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.ApprovalRequestSpecification;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.service.approval.StaleRequestCloser;
import vn.ipoms.service.common.CodeGeneratorService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApprovalRequestServiceImpl implements ApprovalRequestService {
    private final ApprovalRequestRepository repository;
    private final CreditRequestRepository creditRequestRepository;
    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final RxOrderRepository rxOrderRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final vn.ipoms.repository.warranty.WarrantyTicketRepository warrantyTicketRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final UserRepository userRepository;
    private final StaleRequestCloser staleRequestCloser;
    private final EmailService emailService;
    private final AttachmentRepository attachmentRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final SystemParameterService systemParameterService;
    private static final java.security.SecureRandom PASSWORD_RANDOM = new java.security.SecureRandom();

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void requestNewDealerTerms(
            Dealer dealer,
            BigDecimal requestedDiscount,
            BigDecimal permittedDiscount,
            String reason,
            User requestedBy) {
        repository.save(ApprovalRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.AP))
                .requestType(ApprovalRequestType.NEW_DEALER_TERMS)
                .dealer(dealer)
                .requestedValue(requestedDiscount)
                .permittedValue(permittedDiscount)
                .reason(reason)
                .status(ApprovalStatus.PENDING)
                .requestedBy(requestedBy)
                .build());
    }

    @Override
    public ApprovalRequestPageResponse getRequests(ApprovalRequestFilter filter, Pageable pageable) {
        var page = PageResponse.from(repository.findAll(
                ApprovalRequestSpecification.from(filter), pageable), request -> toResponse(request, false));
        ApprovalRequestFilter pendingFilter = copyForPendingSummary(filter);
        List<ApprovalRequest> pending = repository.findAll(
                ApprovalRequestSpecification.from(pendingFilter));
        List<ApprovalRequestPageResponse.PendingByType> counts = new ArrayList<>();
        for (ApprovalRequestType type : ApprovalRequestType.values()) {
            counts.add(new ApprovalRequestPageResponse.PendingByType(type,
                    pending.stream().filter(request -> request.getRequestType() == type).count()));
        }
        return ApprovalRequestPageResponse.of(page, counts);
    }

    private ApprovalRequestFilter copyForPendingSummary(ApprovalRequestFilter source) {
        ApprovalRequestFilter copy = new ApprovalRequestFilter();
        copy.setDealerId(source.getDealerId());
        copy.setStatus(ApprovalStatus.PENDING);
        copy.setSalesEmployeeId(source.getSalesEmployeeId());
        copy.setFromDate(source.getFromDate());
        copy.setToDate(source.getToDate());
        copy.setKeyword(source.getKeyword());
        return copy;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ApprovalRequestResponse createDealerDiscountRequest(CreateDealerDiscountRequest input) {
        Long userId = currentUserId();
        Dealer dealer = dealerRepository.findByIdForUpdate(input.dealerId())
                .orElseThrow(ResourceNotFoundException::new);
        requireAssignedSales(dealer.getId(), userId);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.DEALER_NOT_ACTIVE);
        }
        if (input.discountPercent().compareTo(dealer.getDefaultDiscountPct()) == 0) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        if (repository.existsByDealerIdAndRequestTypeAndStatus(
                dealer.getId(), ApprovalRequestType.DEALER_DISCOUNT, ApprovalStatus.PENDING)) {
            throw new AppException(ErrorCode.DISCOUNT_REQUEST_PENDING);
        }

        ApprovalRequest request = ApprovalRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.AP))
                .requestType(ApprovalRequestType.DEALER_DISCOUNT)
                .dealer(dealer)
                .requestedValue(input.discountPercent())
                .permittedValue(systemParameterService.getRequiredDecimal("MAX_DISCOUNT_PERCENT"))
                .currentDiscountPct(dealer.getDefaultDiscountPct())
                .reason(input.reason().strip())
                .status(ApprovalStatus.PENDING)
                .requestedBy(userRepository.getReferenceById(userId))
                .build();
        return toResponse(repository.saveAndFlush(request), true);
    }

    private void requireAssignedSales(Long dealerId, Long userId) {
        if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(
                dealerId, userId)) {
            throw new ResourceNotFoundException();
        }
    }

    @Override
    public ApprovalRequestResponse getRequest(Long id) {
        ApprovalRequest request = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!SecurityUtils.hasAuthority("APPROVAL_REQUEST_REVIEW")) {
            Dealer dealer = request.getDealer();
            if (dealer == null && request.getRxOrder() != null) {
                dealer = request.getRxOrder().getDealer();
            }
            if (dealer == null && request.getWarrantyRequest() != null) {
                dealer = request.getWarrantyRequest().getOrderItem().getRxOrder().getDealer();
            }
            if (!SecurityUtils.hasRole("SALES") || dealer == null) {
                throw new ResourceNotFoundException();
            }
            requireAssignedSales(dealer.getId(), currentUserId());
        }
        return toResponse(request, true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.APPROVE, entity = "ApprovalRequest", reasonArgument = 1)
    public ApprovalRequestResponse approve(Long id, ReviewApprovalRequest input) {
        ApprovalRequest request = pending(id, input.getVersion());
        switch (request.getRequestType()) {
            case NEW_DEALER_TERMS -> {
                var dealer = request.getDealer();
                if (dealer == null || dealer.getStatus() != DealerStatus.PENDING_APPROVAL) stateChanged(request.getId());
                dealer.setStatus(DealerStatus.ACTIVE);
                dealer.setUpdatedBy(currentUserId());
                activateDealerAccount(dealer.getHeadOfficeUser());
                branchRepository.findByDealerIdOrderByBranchCodeAsc(dealer.getId()).forEach(branch -> {
                    activateDealerAccount(branch.getUser());
                });
                dealerRepository.save(dealer);
            }
            case DEALER_DISCOUNT -> {
                var dealer = request.getDealer();
                if (dealer == null || dealer.getStatus() != DealerStatus.ACTIVE) stateChanged(request.getId());
                dealer.setDefaultDiscountPct(request.getRequestedValue());
                dealer.setUpdatedBy(currentUserId());
                dealerRepository.save(dealer);
            }
            case ORDER_DISCOUNT -> {
                var order = request.getRxOrder();
                if (order == null || !order.isHoldDiscount()
                        || !order.getOrderStatus().getId().equals(OrderStatusCode.PENDING.getId())) stateChanged(request.getId());
                order.setHoldDiscount(false);
                rxOrderRepository.save(order);
            }
            case WARRANTY_PRICE -> {
                var warranty = request.getWarrantyRequest();
                validateWarrantyTarget(request);
                warranty.setPriceType(WarrantyPriceType.PREFERENTIAL);
                warranty.setPricePerEye(request.getRequestedValue());
                warrantyRequestRepository.save(warranty);
            }
        }
        decide(request, ApprovalStatus.APPROVED, input.getNote());
        ApprovalRequest saved = repository.saveAndFlush(request);
        notifyDecisionAfterCommit(saved);
        return toResponse(saved, true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.REJECT, entity = "ApprovalRequest", reasonArgument = 1)
    public ApprovalRequestResponse reject(Long id, RejectRequest input) {
        ApprovalRequest request = pending(id, input.getVersion());
        switch (request.getRequestType()) {
            case NEW_DEALER_TERMS -> {
                var dealer = request.getDealer();
                if (dealer == null || dealer.getStatus() != DealerStatus.PENDING_APPROVAL) stateChanged(request.getId());
                dealer.setStatus(DealerStatus.REJECTED);
                dealer.setUpdatedBy(currentUserId());
                dealer.getHeadOfficeUser().setStatus(UserAccountStatus.LOCKED);
                branchRepository.findByDealerIdOrderByBranchCodeAsc(dealer.getId()).forEach(branch -> {
                    branch.getUser().setStatus(UserAccountStatus.LOCKED);
                    userRepository.save(branch.getUser());
                });
                userRepository.save(dealer.getHeadOfficeUser());
                dealerRepository.save(dealer);
            }
            case DEALER_DISCOUNT -> {
                var dealer = request.getDealer();
                if (dealer == null || dealer.getStatus() != DealerStatus.ACTIVE) stateChanged(request.getId());
            }
            case ORDER_DISCOUNT -> {
                var order = request.getRxOrder();
                if (order == null || !order.isHoldDiscount()) stateChanged(request.getId());
                order.setHoldDiscount(false);
                order.setHoldCredit(false);
                order.setHoldReason(null);
                orderStateMachineService.transition(order.getId(), OrderStatusCode.RETURNED,
                        input.getReason(), currentUserId());
                creditRequestRepository
                        .findFirstByRxOrderIdAndStatus(order.getId(), ApprovalStatus.PENDING)
                        .ifPresent(credit -> {
                            credit.setStatus(ApprovalStatus.CLOSED);
                            credit.setDecisionNote(
                                    "The order discount request was rejected and the order was returned.");
                        });
            }
            case WARRANTY_PRICE -> validateWarrantyTarget(request);
        }
        decide(request, ApprovalStatus.REJECTED, input.getReason());
        ApprovalRequest saved = repository.saveAndFlush(request);
        notifyDecisionAfterCommit(saved);
        return toResponse(saved, true);
    }

    private void validateWarrantyTarget(ApprovalRequest request) {
        var warranty = request.getWarrantyRequest();
        if (warranty == null || warranty.getProcessingStatus() == vn.ipoms.entity.enums.WarrantyProcessingStatus.CLOSED
                || warranty.getProcessingStatus() == vn.ipoms.entity.enums.WarrantyProcessingStatus.IN_PRODUCTION) {
            stateChanged(request.getId());
        }
    }

    private void activateDealerAccount(User account) {
        byte[] bytes = new byte[24];
        PASSWORD_RANDOM.nextBytes(bytes);
        String temporaryPassword = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        account.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        account.setStatus(UserAccountStatus.ACTIVE);
        account.setMustChangePassword(true);
        account.setFailedLoginCount(0);
        account.setLockedUntil(null);
        account.setAuthValidAfter(vn.ipoms.util.DateTimeUtils.now().withNano(0).plusSeconds(1));
        userRepository.save(account);
        String address = account.getEmail();
        if (address == null || address.isBlank()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emailService.send(address, "Thông tin đăng nhập IPOMS",
                        "Email: " + address + "\nMật khẩu tạm: " + temporaryPassword
                                + "\nBạn cần đổi mật khẩu khi đăng nhập lần đầu.", false);
            }
        });
    }

    private ApprovalRequest pending(Long id, Integer version) {
        ApprovalRequest request = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!version.equals(request.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
        if (request.getStatus() != ApprovalStatus.PENDING) {
            throw new AppException(ErrorCode.APPROVAL_REQUEST_STATE_CHANGED);
        }
        return request;
    }

    private void stateChanged(Long requestId) {
        staleRequestCloser.closeApprovalRequest(requestId);
        throw new AppException(ErrorCode.APPROVAL_REQUEST_STATE_CHANGED);
    }

    private void decide(ApprovalRequest request, ApprovalStatus status, String note) {
        request.setStatus(status);
        request.setDecisionNote(note);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(userRepository.getReferenceById(currentUserId()));
    }

    /** GBR-DR-10: notify the requesting Sales and all active Accountant accounts after commit. */
    private void notifyDecisionAfterCommit(ApprovalRequest request) {
        Set<String> recipients = new LinkedHashSet<>();
        java.util.Optional.ofNullable(request.getRequestedBy()).map(User::getEmail)
                .filter(email -> !email.isBlank()).ifPresent(recipients::add);
        userRepository.findActiveRecipientsByRoleCode(RoleCode.ACCOUNTANT.name()).stream()
                .map(user -> user.getEmail()).filter(email -> email != null && !email.isBlank())
                .forEach(recipients::add);
        if (recipients.isEmpty()) return;
        String subject = "IPOMS approval " + request.getRequestCode() + " - " + request.getStatus();
        String body = "Approval request " + request.getRequestCode() + " (" + request.getRequestType()
                + ") was " + request.getStatus() + "."
                + (request.getDecisionNote() == null || request.getDecisionNote().isBlank()
                        ? "" : " Decision note: " + request.getDecisionNote());
        Runnable send = () -> recipients.forEach(email -> emailService.send(email, subject, body, false));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { send.run(); }
            });
        } else {
            send.run();
        }
    }

    private ApprovalRequestResponse toResponse(ApprovalRequest request, boolean includeDetail) {
        var dealer = request.getDealer();
        var order = request.getRxOrder();
        var warranty = request.getWarrantyRequest();
        if (dealer == null && order != null) dealer = order.getDealer();
        if (dealer == null && warranty != null) dealer = warranty.getOrderItem().getRxOrder().getDealer();
        boolean closed = request.getStatus() == ApprovalStatus.CLOSED;
        return ApprovalRequestResponse.builder().id(request.getId()).requestCode(request.getRequestCode())
                .type(request.getRequestType()).status(request.getStatus())
                .target(new ApprovalRequestResponse.Target(dealer == null ? null : dealer.getId(),
                        dealer == null ? null : dealer.getDealerCode(), dealer == null ? null : dealer.getName(),
                        order == null ? null : order.getId(), order == null ? null : order.getOrderCode(),
                        order != null && order.isHoldDiscount(), order != null && order.isHoldCredit(),
                        warranty == null ? null : warranty.getId(), warranty == null ? null : warranty.getRequestCode()))
                .requestedValue(request.getRequestedValue()).permittedValue(request.getPermittedValue())
                .currentDiscountPct(request.getCurrentDiscountPct())
                .reason(request.getReason()).requestedBy(user(request.getRequestedBy()))
                .requestedAt(request.getRequestedAt()).decidedBy(user(request.getDecidedBy()))
                .decidedAt(request.getDecidedAt())
                .decisionNote(closed ? null : request.getDecisionNote())
                .closedReason(closed ? request.getDecisionNote() : null)
                .version(request.getVersion())
                .dealerDetail(includeDetail ? dealerDetail(dealer) : null)
                .orderDetail(includeDetail ? orderDetail(order) : null)
                .warrantyDetail(includeDetail ? warrantyDetail(request) : null)
                .recentDecisions(includeDetail ? recent(dealer, request.getId()) : List.of())
                .build();
    }

    private ApprovalRequestResponse.WarrantyDetail warrantyDetail(ApprovalRequest request) {
        var warranty = request.getWarrantyRequest();
        if (warranty == null) return null;
        var order = warranty.getOrderItem().getRxOrder();
        String ticket = warrantyTicketRepository.findByRxOrderId(order.getId())
                .map(vn.ipoms.entity.warranty.WarrantyTicket::getTicketCode).orElse(null);
        var eye = warranty.getEye();
        var eyes = eye == vn.ipoms.entity.enums.WarrantyEye.BOTH ? List.of("R", "L") : List.of(eye.name());
        return new ApprovalRequestResponse.WarrantyDetail(warranty.getId(), warranty.getRequestCode(), ticket,
                order.getOrderCode(), eyes, warranty.getWarrantyResult() == null ? null : warranty.getWarrantyResult().name(),
                request.getPermittedValue(), request.getRequestedValue());
    }

    private ApprovalRequestResponse.DealerDetail dealerDetail(vn.ipoms.entity.dealer.Dealer dealer) {
        if (dealer == null) return null;
        var branches = branchRepository.findByDealerIdOrderByBranchCodeAsc(dealer.getId()).stream()
                .map(branch -> new ApprovalRequestResponse.BranchRef(branch.getId(), branch.getBranchCode(),
                        branch.getName(), branch.getAddress(), branch.getStatus().name())).toList();
        return new ApprovalRequestResponse.DealerDetail(dealer.getId(), dealer.getDealerCode(),
                dealer.getCodeStatus().name(), dealer.getName(), dealer.getTaxCode(), dealer.getAddress(),
                dealer.getContactPerson(), dealer.getPhone(), dealer.getEmail(), dealer.getCreditLimit(),
                dealer.getDefaultDiscountPct(), branches,
                attachmentRepository.findFirstByDealerIdOrderByUploadedAtDesc(dealer.getId())
                        .map(file -> file.getFileUrl()).orElse(null));
    }

    private ApprovalRequestResponse.OrderDetail orderDetail(vn.ipoms.entity.order.RxOrder order) {
        if (order == null) return null;
        var products = order.getItems().stream().map(item -> new ApprovalRequestResponse.ProductLine(
                item.getId(), item.getLensProduct().getDaisyCode(), item.getLensProduct().getNameDaisy(),
                item.getQuantity(), item.getUnitPrice(), item.getLineTotal())).toList();
        return new ApprovalRequestResponse.OrderDetail(order.getId(), order.getOrderCode(),
                order.getBranch() == null ? null : order.getBranch().getName(), order.getSubmittedAt(), products,
                order.getRetailTotal(), order.getDiscountPct(), order.getTotalAmount(),
                order.isHoldDiscount(), order.isHoldCredit());
    }

    private List<ApprovalRequestResponse.RecentDecision> recent(
            vn.ipoms.entity.dealer.Dealer dealer, Long excludedId) {
        if (dealer == null) return List.of();
        ApprovalRequestFilter filter = new ApprovalRequestFilter();
        filter.setDealerId(dealer.getId());
        return repository.findAll(ApprovalRequestSpecification.from(filter), PageRequest.of(0, 6,
                        Sort.by(Sort.Direction.DESC, "requestedAt"))).stream()
                .filter(item -> !item.getId().equals(excludedId)).limit(5)
                .map(item -> new ApprovalRequestResponse.RecentDecision(item.getId(), item.getRequestCode(),
                        item.getRequestType(), item.getStatus(), item.getRequestedAt(),
                        item.getDecidedBy() == null ? null : item.getDecidedBy().getUsername(),
                        item.getDecidedAt(), item.getDecisionNote())).toList();
    }

    private ApprovalRequestResponse.UserRef user(vn.ipoms.entity.account.User user) {
        return user == null ? null : new ApprovalRequestResponse.UserRef(user.getId(), user.getUsername());
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
