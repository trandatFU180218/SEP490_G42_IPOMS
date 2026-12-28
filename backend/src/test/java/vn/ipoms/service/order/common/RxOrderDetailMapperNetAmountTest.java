package vn.ipoms.service.order.common;

import java.math.BigDecimal;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderAdditionalService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;

/**
 * An order discounted by amount is sent again with the exact amount, not with its rounded percent: 666,667 of
 * 1,000,000 is 33.33%, and 33.33% of 1,000,000 would give 666,700.
 */
class RxOrderDetailMapperNetAmountTest {

    private RxOrderDetailMapper mapper;
    private RxOrder order;

    @BeforeEach
    void setUp() {
        mapper = new RxOrderDetailMapper(Mockito.mock(RecallRequestRepository.class),
                Mockito.mock(AttachmentRepository.class), Mockito.mock(OrderStatusHistoryRepository.class),
                Mockito.mock(EmployeeRepository.class));

        order = RxOrder.builder().id(1L).dealer(Dealer.builder().id(3L).build())
                .orderStatus(OrderStatus.builder().code(OrderStatusCode.PENDING.name()).build())
                .discountInput(DiscountInput.AMOUNT).discountPct(new BigDecimal("33.33"))
                .retailTotal(new BigDecimal("1200000")).totalAmount(new BigDecimal("866667")).build();
        order.addOrderService(RxOrderAdditionalService.builder().unitPrice(new BigDecimal("200000"))
                .additionalService(AdditionalService.builder().serviceCode("010009").name("Gap").build()).build());
    }

    @Test
    @DisplayName("Đơn nhập theo số tiền: trả đúng số đã nhập, không gồm phí theo đơn")
    void amountOrderReturnsTheEnteredAmount() {
        RxOrderResponse response = mapper.toDetail(order, true, true);

        Assertions.assertThat(response.getDiscountInput()).isEqualTo(DiscountInput.AMOUNT);
        Assertions.assertThat(response.getNetAmount()).isEqualByComparingTo("666667");
        Assertions.assertThat(response.getTotal()).isEqualByComparingTo("866667");
    }

    @Test
    @DisplayName("Đơn nhập theo %: không có số tiền nhập")
    void percentOrderHasNoNetAmount() {
        order.setDiscountInput(DiscountInput.PERCENT);

        RxOrderResponse response = mapper.toDetail(order, true, true);

        Assertions.assertThat(response.getDiscountInput()).isEqualTo(DiscountInput.PERCENT);
        Assertions.assertThat(response.getNetAmount()).isNull();
    }

    @Test
    @DisplayName("Vai trò không được xem giá sau chiết khấu: không có cách nhập và số tiền nhập")
    void netAmountIsHiddenWithTheTotal() {
        RxOrderResponse response = mapper.toDetail(order, true, false);

        Assertions.assertThat(response.getDiscountInput()).isNull();
        Assertions.assertThat(response.getNetAmount()).isNull();
    }
}
