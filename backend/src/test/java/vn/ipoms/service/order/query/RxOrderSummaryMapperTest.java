package vn.ipoms.service.order.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.catalog.LensProduct;

/** UC-DE-04 step 3: the lens product column of the order list. */
class RxOrderSummaryMapperTest {

    @Test
    @DisplayName("V51 [Normal]: Đơn tách thành dòng cặp và dòng lẻ cùng một tròng: tên tròng chỉ hiện một lần")
    void lensNameIsShownOncePerProduct() {
        LensProduct lens = LensProduct.builder().nameDaisy("Single vision 1.56").build();
        List<OrderItem> items = List.of(OrderItem.builder().lensProduct(lens).build(),
                OrderItem.builder().lensProduct(lens).build());
        RxOrder order = RxOrder.builder().dealer(Dealer.builder().name("Đại lý 1").build())
                .orderStatus(OrderStatus.builder().code("PENDING").build()).build();

        RxOrderSummaryResponse row = new RxOrderSummaryMapper().toSummary(order, items, true, true);

        assertThat(row.getLensNames()).containsExactly("Single vision 1.56");
    }
}
