package vn.ipoms.service.dealer.impl;

import java.util.List;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.DealerSpecification;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.dealer.DealerService;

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
        return PageResponse.from(dealerRepository.findAll(spec, pageable), dealerMapper::toResponse);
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
