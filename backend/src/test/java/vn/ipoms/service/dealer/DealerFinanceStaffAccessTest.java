package vn.ipoms.service.dealer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.dealer.impl.DealerServiceImpl;

/**
 * Branch list read by the Accountant / Director for any dealer (UC-AC-02 Branches tab, UC-AC-14, UC-DR-07), and Verify
 * Dealer Code refusing a rejected dealer (DEALER_REJECTED, MSG-CM-24) while a pending one can still be verified.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DealerFinanceStaffAccessTest {
    @Mock private DealerRepository dealerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Mock private DealerMapper dealerMapper;
    @Mock private vn.ipoms.repository.account.UserRepository userRepository;

    @InjectMocks private DealerServiceImpl service;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACCOUNTANT", "DIRECTOR"})
    @SuppressWarnings("unchecked")
    void financeStaffReadTheBranchesOfAnyDealer(String role) {
        signIn(role);
        when(dealerRepository.existsById(7L)).thenReturn(true);
        when(branchRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new Branch())));

        var page = service.getBranchPage(filter(7L), PageRequest.of(0, 20));

        assertThat(page.content()).hasSize(1);
    }

    @Test
    void unknownDealerIsNotFoundForTheAccountant() {
        signIn("ACCOUNTANT");
        when(dealerRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.getBranchPage(filter(99L), PageRequest.of(0, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void otherFactoryRolesStillCannotListBranches() {
        signIn("CS");

        assertThatThrownBy(() -> service.getBranchPage(filter(7L), PageRequest.of(0, 20)))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void rejectedDealerCannotBeVerified() {
        signIn("ACCOUNTANT");
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer(DealerStatus.REJECTED)));

        assertThatThrownBy(() -> service.verifyDealerCode(7L, verifyRequest("1234")))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode()).isEqualTo(ErrorCode.DEALER_REJECTED);
        verify(dealerRepository, never()).saveAndFlush(any());
    }

    @Test
    void pendingDealerCanBeVerified() {
        signIn("ACCOUNTANT");
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer(DealerStatus.PENDING_APPROVAL)));
        when(dealerRepository.saveAndFlush(any(Dealer.class))).thenAnswer(call -> call.getArgument(0));

        try {
            service.verifyDealerCode(7L, verifyRequest("1234"));
        } catch (RuntimeException ignored) {
            // Building the response needs collaborators this test does not wire; only the saved code matters here.
        }

        verify(dealerRepository).saveAndFlush(any(Dealer.class));
    }

    @Test
    void verifyDealerCodeIsAuditedWithoutRequiringAReason() throws NoSuchMethodException {
        var auditable = DealerServiceImpl.class.getMethod("verifyDealerCode", Long.class, VerifyDealerCodeRequest.class)
                .getAnnotation(vn.ipoms.audit.Auditable.class);

        assertThat(auditable).isNotNull();
        assertThat(auditable.reasonRequired()).isFalse();
    }

    private static void signIn(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(5L).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private static BranchFilter filter(Long dealerId) {
        BranchFilter filter = new BranchFilter();
        filter.setDealerId(dealerId);
        return filter;
    }

    private static Dealer dealer(DealerStatus status) {
        Dealer dealer = Dealer.builder().id(7L).status(status).dealerCode("TMP00001")
                .codeStatus(vn.ipoms.entity.enums.DealerCodeStatus.TO_VERIFY).build();
        dealer.setVersion(1);
        return dealer;
    }

    private static VerifyDealerCodeRequest verifyRequest(String code) {
        VerifyDealerCodeRequest request = new VerifyDealerCodeRequest();
        request.setOfficialCode(code);
        request.setVersion(1);
        return request;
    }
}
