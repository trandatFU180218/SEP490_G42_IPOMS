package vn.ipoms.service.order.common;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.order.RxOrderSpecification;
import vn.ipoms.security.SecurityUtils;

/**
 * Data scope of RX orders (GBR-CM-23): Branch sees its branch, Head Office its dealer, Sales the
 * dealers assigned to them, factory staff every dealer. The single place the order scope is built.
 */
@Component
@RequiredArgsConstructor
public class RxOrderAccessScope {

    private final RxOrderRepository rxOrderRepository;
    private final BranchRepository branchRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;

    /** An order visible to the caller (scope, own drafts only, not deleted); 404 otherwise (MSG-CM-24). */
    public RxOrder findVisibleOrder(Long id, Long userId) {
        Specification<RxOrder> spec = Specification
                .<RxOrder>where((root, query, cb) -> cb.equal(root.get("id"), id))
                .and(RxOrderSpecification.notDeleted())
                .and(RxOrderSpecification.draftVisibleTo(userId))
                .and(listScope(new RxOrderFilter(), userId));
        return rxOrderRepository.findOne(spec).orElseThrow(ResourceNotFoundException::new);
    }

    /**
     * Data scope of the order list (GBR-CM-23). A dealerId / branchId outside the scope is
     * rejected with MSG-CM-23 instead of silently returning an empty page (UC-DE-04 2.2).
     * Returns null for CS, Accountant and Director (every dealer).
     */
    public Specification<RxOrder> listScope(RxOrderFilter filter, Long userId) {
        Optional<Long> dealerScope = SecurityUtils.getCurrentDealerScope();
        if (dealerScope.isPresent()) {
            Long dealerId = dealerScope.get();
            if (filter.getDealerId() != null && !filter.getDealerId().equals(dealerId)) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            Optional<Long> branchScope = SecurityUtils.getCurrentBranchScope();
            if (branchScope.isPresent()) {
                if (filter.getBranchId() != null && !filter.getBranchId().equals(branchScope.get())) {
                    throw new AppException(ErrorCode.FORBIDDEN);
                }
                return RxOrderSpecification.branch(branchScope.get());
            }
            if (filter.getBranchId() != null
                    && branchRepository.findByIdAndDealerId(filter.getBranchId(), dealerId).isEmpty()) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            return RxOrderSpecification.dealer(dealerId);
        }
        if (SecurityUtils.hasRole(RoleCode.SALES.name())) {
            if (filter.getDealerId() != null) {
                checkSalesDealer(filter.getDealerId(), userId);
            }
            if (filter.getBranchId() != null) {
                Long branchDealerId = branchRepository.findById(filter.getBranchId())
                        .map(branch -> branch.getDealer().getId())
                        .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
                checkSalesDealer(branchDealerId, userId);
            }
            return RxOrderSpecification.salesUser(userId);
        }

        // A dealer account without a linked dealer has no scope: refuse it, never fall through to "every dealer".
        if (SecurityUtils.hasRole(RoleCode.DEALER.name()) || SecurityUtils.hasRole(RoleCode.BRANCH.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        return null; // CS, Accountant, Director: every dealer
    }

    private void checkSalesDealer(Long dealerId, Long userId) {
        if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }
}
