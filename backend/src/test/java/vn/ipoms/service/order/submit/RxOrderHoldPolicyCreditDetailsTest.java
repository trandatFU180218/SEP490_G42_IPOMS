package vn.ipoms.service.order.submit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.finance.CreditCalculationService;

/**
 * MSG-CM-34 (422 CREDIT_APPROVAL_CONFIRMATION_REQUIRED) asks the submitter to confirm a held order. For a Dealer or
 * Branch account the answer carries no figures: the Branch sees no debt or credit (GBR-DE-04) and the order total after
 * discount is not for dealer screens (GBR-CM-08). Sales still receives them.
 */
class RxOrderHoldPolicyCreditDetailsTest {

    private final CreditCalculationService creditCalculationService = mock(CreditCalculationService.class);
    private RxOrderHoldPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new RxOrderHoldPolicy(creditCalculationService, mock(SystemParameterRepository.class),
                mock(ApprovalRequestRepository.class), mock(CreditRequestRepository.class),
                mock(UserRepository.class), mock(CodeGeneratorService.class));
        when(creditCalculationService.calculate(anyLong(), eq(false))).thenReturn(CreditStatusResponse.builder()
                .currentDebt(new BigDecimal("4000000")).openOrders(new BigDecimal("500000"))
                .prepayment(BigDecimal.ZERO).overdueAmount(BigDecimal.ZERO).build());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEALER", "BRANCH"})
    void dealerAccountsGetTheQuestionWithoutFigures(String role) {
        signIn(role, 7L);

        AppException error = overLimit();

        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
        assertThat(error.getDetails()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALES", "CS"})
    void internalSubmittersStillGetTheFigures(String role) {
        signIn(role, null);

        AppException error = overLimit();

        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
        assertThat(error.getDetails()).containsKeys("creditLimit", "currentDebt", "orderTotal", "creditUsedAfter");
    }

    private AppException overLimit() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setCreditLimit(new BigDecimal("5000000"));
        RxOrder order = new RxOrder();
        order.setDealer(dealer);
        order.setTotalAmount(new BigDecimal("880000"));
        List<String> warnings = new ArrayList<>();
        return catchThrowableOfType(() -> policy.checkCredit(order, new SubmitRxOrderRequest(), warnings),
                AppException.class);
    }

    private static void signIn(String role, Long dealerId) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(3L).username("u").dealerId(dealerId).authorities(authorities)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
