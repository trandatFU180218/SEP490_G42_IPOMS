package vn.ipoms.service.dealer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.dealer.impl.DealerServiceImpl;
import vn.ipoms.service.finance.CreditCalculationService;

/** UC-AC-03 step 7.1 / GBR-AC-16: only a limit increase re-checks held orders; released codes go back for MSG-AC-42. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UpdateCreditTermsReleaseTest {
    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private DealerMapper dealerMapper;
    @Mock private SystemParameterRepository systemParameterRepository;
    @Mock private CreditCalculationService creditCalculationService;
    @Mock private vn.ipoms.audit.DealerAuditHistoryReader dealerAuditHistoryReader;

    @InjectMocks private DealerServiceImpl service;

    private Dealer dealer;

    @BeforeEach
    void setUp() {
        dealer = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).creditLimit(BigDecimal.valueOf(10_000_000))
                .paymentTermDays(30).build();
        dealer.setVersion(1);
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.saveAndFlush(any(Dealer.class))).thenAnswer(call -> call.getArgument(0));
        when(dealerMapper.toResponse(any(Dealer.class))).thenAnswer(call -> new DealerResponse());
        when(creditCalculationService.calculate(anyLong(), org.mockito.ArgumentMatchers.eq(false)))
                .thenReturn(CreditStatusResponse.builder().build());
        var principal = UserPrincipal.builder().id(5L).authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void limitIncreaseReleasesHeldOrdersAndReturnsTheirCodes() {
        when(creditCalculationService.releaseHeldOrders(7L))
                .thenReturn(List.of(RxOrder.builder().orderCode("RX-1").build(), RxOrder.builder().orderCode("RX-2").build()));

        DealerResponse response = service.updateCreditTerms(7L, request(15_000_000));

        assertThat(response.getReleasedOrderCodes()).containsExactly("RX-1", "RX-2");
    }

    @Test
    void limitDecreaseDoesNotReleaseAnything() {
        DealerResponse response = service.updateCreditTerms(7L, request(8_000_000));

        assertThat(response.getReleasedOrderCodes()).isEmpty();
        verify(creditCalculationService, never()).releaseHeldOrders(anyLong());
    }

    private UpdateCreditTermsRequest request(long limit) {
        UpdateCreditTermsRequest request = new UpdateCreditTermsRequest();
        request.setCreditLimit(BigDecimal.valueOf(limit));
        request.setPaymentTermDays(30);
        request.setReason("Review");
        request.setVersion(1);
        return request;
    }
}
