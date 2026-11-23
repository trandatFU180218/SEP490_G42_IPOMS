package vn.ipoms.service.order.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.order.RxOrderSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderQueryService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryServiceImpl implements OrderQueryService {

    private final RxOrderRepository rxOrderRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;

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
    public List<OrderStatusHistory> getOrderHistory(Long orderId) {
        if (SecurityUtils.hasRole(RoleCode.CS.name())) {
            var visibleOrder = RxOrderSpecification.notDeleted()
                    .and(RxOrderSpecification.submittedAndReleasedForCs())
                    .and((root, query, cb) -> cb.equal(root.get("id"), orderId));

            if (!rxOrderRepository.exists(visibleOrder)) {
                throw new ResourceNotFoundException();
            }
        }

        return orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtAsc(orderId);
    }
}
