package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;

/** UC-DE-01 flows 12.1 and 12.2 (GBR-CM-17): limit 10,000,000, warning at 80%, 5,000,000 already used. */
class RxOrderHoldPolicyCreditTest {

    private static final long DEALER_ID = 7L;

    private final CreditCalculationService creditCalculationService = Mockito.mock(CreditCalculationService.class);
    private final SystemParameterRepository parameterRepository = Mockito.mock(SystemParameterRepository.class);
    private final RxOrder order = new RxOrder();
    private final List<String> warnings = new ArrayList<>();
    private RxOrderHoldPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new RxOrderHoldPolicy(creditCalculationService, parameterRepository,
                Mockito.mock(ApprovalRequestRepository.class), Mockito.mock(CreditRequestRepository.class),
                Mockito.mock(UserRepository.class), Mockito.mock(CodeGeneratorService.class));
        Mockito.when(parameterRepository.findByParamKey("CREDIT_WARNING_PERCENT"))
                .thenReturn(Optional.of(SystemParameter.builder().paramValue("80").build()));
        prepayment(0);

        order.setDealer(Dealer.builder().id(DEALER_ID).creditLimit(money(10_000_000)).build());
    }

    @ParameterizedTest(name = "{0}: đơn {1} đ, cảnh báo {2}, giữ đơn {3}")
    @CsvSource({
            "F1 ngay dưới mức cảnh báo, 2999999, false, false",
            "F2 đúng mức cảnh báo,      3000000, true,  false",
            "F3 ngay dưới hạn mức,      4999999, true,  false",
            "F4 đúng hạn mức,           5000000, false, true"
    })
    @DisplayName("F1-F4 [Boundary]: Mức cảnh báo và hạn mức công nợ")
    void warningAndHoldThresholds(String label, long orderTotal, boolean warned, boolean held) {
        order.setTotalAmount(money(orderTotal));

        check();

        Assertions.assertThat(warnings.contains("MSG-CM-33")).isEqualTo(warned);
        Assertions.assertThat(order.isHoldCredit()).isEqualTo(held);
    }

    @Test
    @DisplayName("F7 [Normal]: Chỉ vượt hạn mức khi chưa trừ chiết khấu thì không bị giữ")
    void theTotalAfterDiscountIsChecked() {
        order.setRetailTotal(money(5_500_000));
        order.setTotalAmount(money(4_400_000));

        check();

        Assertions.assertThat(order.isHoldCredit()).isFalse();
    }

    @Test
    @DisplayName("N3 [Normal]: Tiền trả trước được trừ khỏi công nợ khi so với hạn mức")
    void prepaymentLowersTheCreditUsed() {
        prepayment(1_000_000);
        order.setTotalAmount(money(5_000_000));

        RxOrderHoldPolicy.CreditFigures figures = check();

        Assertions.assertThat(figures.creditUsed()).isEqualByComparingTo(money(9_000_000));
        Assertions.assertThat(order.isHoldCredit()).isFalse();
    }

    private RxOrderHoldPolicy.CreditFigures check() {
        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setCreditApprovalConfirmed(true);
        return policy.checkCredit(order, request, warnings);
    }

    /** Debt 4,000,000 + open orders 1,000,000. */
    private void prepayment(long amount) {
        Mockito.when(creditCalculationService.calculate(DEALER_ID, false)).thenReturn(CreditStatusResponse.builder()
                .currentDebt(money(4_000_000)).openOrders(money(1_000_000)).prepayment(money(amount))
                .overdueAmount(BigDecimal.ZERO).build());
    }

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
