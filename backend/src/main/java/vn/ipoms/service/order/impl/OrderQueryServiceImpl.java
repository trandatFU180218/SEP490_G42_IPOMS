package vn.ipoms.service.order.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.order.RxOrderSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderQueryService;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryServiceImpl implements OrderQueryService {

    private final RxOrderRepository rxOrderRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final EmployeeRepository employeeRepository;

    @Override
    public Page<RxOrder> searchOrders(Specification<RxOrder> spec, Pageable pageable) {
        return rxOrderRepository.findAll(spec, pageable);
    }

    @Override
    public RxOrder getOrderDetail(Long orderId) {
        return rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Override
    public List<OrderStatusHistoryResponse> getOrderHistory(Long orderId) {
        if (SecurityUtils.hasRole(RoleCode.CS.name())) {
            var visibleOrder = RxOrderSpecification.notDeleted()
                    .and(RxOrderSpecification.submittedAndReleasedForCs())
                    .and((root, query, cb) -> cb.equal(root.get("id"), orderId));

            if (!rxOrderRepository.exists(visibleOrder)) {
                throw new ResourceNotFoundException();
            }
        }

        List<OrderStatusHistory> history = orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtAsc(orderId);
        List<Long> actorIds = history.stream()
                .map(OrderStatusHistory::getChangedBy)
                .filter(Objects::nonNull)
                .map(User::getId)
                .distinct()
                .toList();
        Map<Long, String> namesByUserId = actorIds.isEmpty()
                ? Map.of()
                : employeeRepository.findByUserIdIn(actorIds).stream()
                        .filter(employee -> employee.getFullName() != null)
                        .collect(Collectors.toMap(
                                employee -> employee.getUser().getId(),
                                Employee::getFullName));

        return history.stream().map(entry -> {
            User actor = entry.getChangedBy();
            String name = actor == null ? null : namesByUserId.getOrDefault(actor.getId(), actor.getUsername());
            return OrderStatusHistoryResponse.from(entry, name);
        }).toList();
    }
}
