package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.util.StringUtils;

/**
 * Who places an RX order and its header fields: dealer, branch, source, Sales and discount
 * come from the account. The dealer row is locked so two submissions of the same dealer
 * check credit one after the other (DR-24).
 */
@Component
@RequiredArgsConstructor
public class RxOrderHeaderResolver {

    private final SalesAssignmentRepository salesAssignmentRepository;
    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final EmployeeRepository employeeRepository;

    /** Fills the editable fields, then the parties and discount according to the caller's role. */
    public void fillHeader(RxOrder order, SaveRxOrderRequest request, Long userId) {
        fillEditableFields(order, request);

        if (SecurityUtils.hasRole(RoleCode.SALES.name())) {
            Long dealerId = Optional.ofNullable(request.getDealerId())
                    .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
            if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, userId)) {
                throw new ResourceNotFoundException();
            }
            order.setDealer(findDealer(dealerId, true).orElseThrow(ResourceNotFoundException::new));
            order.setBranch(findBranch(request.getBranchId(), dealerId));
            order.setOrderSource(OrderSource.SALES);
            order.setSalesEmployee(employeeRepository.findByUserId(userId)
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN)));
            order.setDiscountInput(Objects.requireNonNullElse(request.getDiscountInput(), DiscountInput.PERCENT));
            order.setDiscountPct(Objects.requireNonNullElse(request.getDiscountPct(), BigDecimal.ZERO));
        } else {
            Long dealerId = SecurityUtils.getCurrentDealerScope()
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
            order.setDealer(findDealer(dealerId, true)
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN)));
            Optional<Long> branchScope = SecurityUtils.getCurrentBranchScope();
            if (branchScope.isPresent()) {
                order.setBranch(findBranch(branchScope.get(), dealerId));
                order.setOrderSource(OrderSource.BRANCH);
            } else {
                order.setBranch(findBranch(request.getBranchId(), dealerId));
                order.setOrderSource(OrderSource.DEALER);
            }
            order.setSalesEmployee(findSalesByCode(request.getSalesEmployeeCode()));
            order.setDiscountInput(DiscountInput.PERCENT);
            order.setDiscountPct(order.getDealer().getDefaultDiscountPct());
        }

        if (order.getDealer().getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    /** Free-text fields the caller may edit; blank values are stored as null. */
    public void fillEditableFields(RxOrder order, SaveRxOrderRequest request) {
        order.setStoreStaffName(StringUtils.trimToNull(request.getStoreStaffName()));
        order.setCustomerName(StringUtils.trimToNull(request.getCustomerName()));
        order.setCustomerPhone(StringUtils.trimToNull(request.getCustomerPhone()));
        order.setContactAddress(StringUtils.trimToNull(request.getContactAddress()));
        order.setUrgent(request.isUrgent());
        order.setRequestedDate(request.getRequestedDate());
        order.setNote(StringUtils.trimToNull(request.getNote()));
    }

    /** With lock = true the dealer row is read FOR UPDATE (DR-24). */
    public Optional<Dealer> findDealer(Long dealerId, boolean lock) {
        return lock ? dealerRepository.findByIdForUpdate(dealerId) : dealerRepository.findById(dealerId);
    }

    /**
     * Receiving branch: required when the dealer has an active branch, otherwise null.
     * A branch outside the dealer or not active is 404.
     */
    private Branch findBranch(Long branchId, Long dealerId) {
        if (branchId == null) {
            if (branchRepository.existsByDealerIdAndStatus(dealerId, ActiveStatus.ACTIVE)) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                "branchId", "Please select a receiving branch.")));
            }
            return null;
        }
        return branchRepository.findByIdAndDealerId(branchId, dealerId)
                .filter(branch -> branch.getStatus() == ActiveStatus.ACTIVE)
                .orElseThrow(ResourceNotFoundException::new);
    }

    /** Sales attached by a dealer or branch account: must be an active employee with the SALES role. */
    private Employee findSalesByCode(String employeeCode) {
        String code = StringUtils.trimToNull(employeeCode);
        if (code == null) {
            return null;
        }
        return employeeRepository.findByEmployeeCode(code)
                .filter(employee -> employee.getStatus() == ActiveStatus.ACTIVE)
                .filter(employee -> employee.getUser() != null && employee.getUser().getUserRoles().stream()
                        .anyMatch(userRole -> RoleCode.SALES.name().equals(userRole.getRole().getCode())))
                .orElseThrow(ResourceNotFoundException::new);
    }
}
