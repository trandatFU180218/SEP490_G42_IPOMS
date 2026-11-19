package vn.ipoms.service.dealer.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.BranchSpecification;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.DealerSpecification;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.service.order.RxOrderService;

/**
 * Data scope: a dealer or branch account only sees its own dealer, a Sales sees the dealers
 * currently assigned to them, factory staff see every dealer.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealerServiceImpl implements DealerService {

    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final DealerMapper dealerMapper;
    private final RxOrderService rxOrderService;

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

    private boolean isSales() {
        return SecurityUtils.hasRole(RoleCode.SALES.name());
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
