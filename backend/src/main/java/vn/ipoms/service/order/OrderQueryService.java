package vn.ipoms.service.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.entity.order.RxOrder;

import java.util.List;

public interface OrderQueryService {

    Page<RxOrder> searchOrders(Specification<RxOrder> spec, Pageable pageable);

    RxOrder getOrderDetail(Long orderId);

    List<OrderStatusHistoryResponse> getOrderHistory(Long orderId);
}
