package vn.ipoms.service.order.submit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;

/**
 * GBR-CM-19: a discount entered by Sales, or by CS on a chargeable "-BH" order, is accepted up to the
 * MAX_DISCOUNT_PERCENT parameter; above it the order needs a reason and waits for the Director, and the
 * approval request stores that maximum. An order the dealer or branch places itself carries the dealer's
 * default discount and is never sent to the Director for it; when Sales sends it again the limit is the
 * higher of the maximum and that default.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RxOrderHoldPolicyDiscountTest {

    private static final BigDecimal DEALER_DEFAULT = new BigDecimal("40");

    /** The two kinds of order whose discount is typed by a person and checked against the maximum. */
    enum EnteredDiscountOrder { SALES, WARRANTY }

    @Mock private CreditCalculationService creditCalculationService;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private ApprovalRequestRepository approvalRequestRepository;
    @Mock private CreditRequestRepository creditRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private CodeGeneratorService codeGeneratorService;

    private RxOrderHoldPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new RxOrderHoldPolicy(creditCalculationService, systemParameterRepository,
                approvalRequestRepository, creditRequestRepository, userRepository, codeGeneratorService);
        maxDiscount("65");
    }

    @ParameterizedTest
    @EnumSource(EnteredDiscountOrder.class)
    void discountAboveDealerDefaultButWithinMaximumIsAccepted(EnteredDiscountOrder kind) {
        RxOrder order = order(kind, "50");

        policy.checkDiscount(order, request(null));

        assertThat(order.isHoldDiscount()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(EnteredDiscountOrder.class)
    void discountEqualToMaximumIsAccepted(EnteredDiscountOrder kind) {
        RxOrder order = order(kind, "65");

        policy.checkDiscount(order, request(null));

        assertThat(order.isHoldDiscount()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(EnteredDiscountOrder.class)
    void discountAboveMaximumWithoutReasonIsRefusedWithTheMaximum(EnteredDiscountOrder kind) {
        RxOrder order = order(kind, "66");

        assertThatThrownBy(() -> policy.checkDiscount(order, request(null)))
                .isInstanceOfSatisfying(AppException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
                    assertThat(exception.getDetails()).containsEntry("permittedPct", new BigDecimal("65"));
                });
    }

    @ParameterizedTest
    @EnumSource(EnteredDiscountOrder.class)
    void discountAboveMaximumWithReasonIsHeldAndTheRequestStoresTheMaximum(EnteredDiscountOrder kind) {
        RxOrder order = order(kind, "66");
        when(userRepository.getReferenceById(7L)).thenReturn(Mockito.mock(User.class));
        when(approvalRequestRepository.save(any(ApprovalRequest.class))).thenAnswer(call -> call.getArgument(0));

        BigDecimal permitted = policy.checkDiscount(order, request("Khách lớn"));
        policy.createDiscountRequest(order, permitted, 7L);

        assertThat(order.isHoldDiscount()).isTrue();
        ArgumentCaptor<ApprovalRequest> saved = ArgumentCaptor.forClass(ApprovalRequest.class);
        Mockito.verify(approvalRequestRepository).save(saved.capture());
        assertThat(saved.getValue().getPermittedValue()).isEqualByComparingTo("65");
        assertThat(saved.getValue().getRequestedValue()).isEqualByComparingTo("66");
    }

    @ParameterizedTest
    @EnumSource(EnteredDiscountOrder.class)
    void thresholdFollowsTheParameter(EnteredDiscountOrder kind) {
        maxDiscount("50");
        RxOrder order = order(kind, "55");

        assertThatThrownBy(() -> policy.checkDiscount(order, request(null)))
                .isInstanceOfSatisfying(AppException.class, exception ->
                        assertThat(exception.getDetails()).containsEntry("permittedPct", new BigDecimal("50")));
    }

    @ParameterizedTest
    @EnumSource(value = OrderSource.class, names = {"DEALER", "BRANCH"})
    void dealerOwnOrderWithDefaultAboveMaximumIsNotHeld(OrderSource source) {
        Dealer dealer = Dealer.builder().defaultDiscountPct(new BigDecimal("70")).build();
        RxOrder order = RxOrder.builder().dealer(dealer).orderSource(source)
                .discountPct(new BigDecimal("70")).build();

        policy.checkDiscount(order, request(null));

        assertThat(order.isHoldDiscount()).isFalse();
    }

    /*
     * UC-DE-13 steps 2.1 and 6.1: Sales sends again a Returned order the dealer or branch placed and may change its
     * discount. The order keeps its source, so the limit is the higher of the maximum and the dealer's default.
     */

    @ParameterizedTest
    @EnumSource(value = OrderSource.class, names = {"DEALER", "BRANCH"})
    void salesResubmittingADealerOrderWithinTheMaximumIsAccepted(OrderSource source) {
        RxOrder order = dealerOrder(source, "40", "50");

        policy.checkDiscount(order, request(null));

        assertThat(order.isHoldDiscount()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = OrderSource.class, names = {"DEALER", "BRANCH"})
    void salesResubmittingADealerOrderAboveTheMaximumNeedsAReason(OrderSource source) {
        RxOrder order = dealerOrder(source, "40", "66");

        assertThatThrownBy(() -> policy.checkDiscount(order, request(null)))
                .isInstanceOfSatisfying(AppException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
                    assertThat(exception.getDetails()).containsEntry("permittedPct", new BigDecimal("65"));
                });
    }

    @ParameterizedTest
    @EnumSource(value = OrderSource.class, names = {"DEALER", "BRANCH"})
    void salesKeepingAnApprovedDefaultAboveTheMaximumIsAccepted(OrderSource source) {
        RxOrder order = dealerOrder(source, "70", "70");

        BigDecimal permitted = policy.checkDiscount(order, request(null));

        assertThat(order.isHoldDiscount()).isFalse();
        assertThat(permitted).isEqualByComparingTo("70");
    }

    @Test
    void warrantyOrderCopyingADealerSourceIsStillCheckedAgainstTheMaximum() {
        RxOrder order = order(EnteredDiscountOrder.WARRANTY, "66");
        assertThat(order.getOrderSource()).isEqualTo(OrderSource.DEALER);

        assertThatThrownBy(() -> policy.checkDiscount(order, request(null)))
                .isInstanceOf(AppException.class);
    }

    private RxOrder order(EnteredDiscountOrder kind, String discount) {
        Dealer dealer = Dealer.builder().defaultDiscountPct(DEALER_DEFAULT).build();
        RxOrder.RxOrderBuilder builder = RxOrder.builder().dealer(dealer).discountPct(new BigDecimal(discount));
        if (kind == EnteredDiscountOrder.SALES) {
            return builder.orderSource(OrderSource.SALES).build();
        }
        // A "-BH" order copies the source of its original order, which a dealer may have placed.
        return builder.orderSource(OrderSource.DEALER).warrantyRequest(new WarrantyRequest()).build();
    }

    private RxOrder dealerOrder(OrderSource source, String dealerDefault, String discount) {
        Dealer dealer = Dealer.builder().defaultDiscountPct(new BigDecimal(dealerDefault)).build();
        return RxOrder.builder().dealer(dealer).orderSource(source).discountPct(new BigDecimal(discount)).build();
    }

    private SubmitRxOrderRequest request(String reason) {
        SubmitRxOrderRequest request = new SubmitRxOrderRequest();
        request.setDiscountApprovalReason(reason);
        return request;
    }

    private void maxDiscount(String value) {
        when(systemParameterRepository.findByParamKey("MAX_DISCOUNT_PERCENT"))
                .thenReturn(Optional.of(SystemParameter.builder()
                        .paramKey("MAX_DISCOUNT_PERCENT").paramValue(value).build()));
    }
}
