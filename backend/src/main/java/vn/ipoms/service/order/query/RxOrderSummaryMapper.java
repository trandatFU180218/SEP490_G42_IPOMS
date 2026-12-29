package vn.ipoms.service.order.query;

import java.util.List;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;

/** One row of the RX order list. */
@Component
public class RxOrderSummaryMapper {

    /**
     * @param showRetail retail total of the order
     * @param showTotal  total amount after discount
     */
    public RxOrderSummaryResponse toSummary(
            RxOrder order, List<OrderItem> items, boolean showRetail, boolean showTotal) {
        Dealer dealer = order.getDealer();
        Branch branch = order.getBranch();
        Employee sales = order.getSalesEmployee();
        return RxOrderSummaryResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .submittedAt(order.getSubmittedAt())
                .dealerName(dealer.getName())
                .branchName(branch != null ? branch.getName() : null)
                .customerName(order.getCustomerName())
                .lensNames(items.stream()
                        .map(item -> item.getLensProduct().getNameDaisy())
                        .distinct()
                        .toList())
                .retailTotal(showRetail ? order.getRetailTotal() : null)
                .total(showTotal ? order.getTotalAmount() : null)
                .status(order.getOrderStatus().getCode())
                .salesName(sales != null ? sales.getFullName() : null)
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .deliveredDate(order.getDeliveredDate())
                .build();
    }
}
