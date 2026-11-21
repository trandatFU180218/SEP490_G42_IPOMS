package vn.ipoms.service.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.dto.request.approval.ReviewApprovalRequest;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.*;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.approval.impl.ApprovalRequestServiceImpl;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.common.SystemParameterService;

class ApprovalRequestServiceImplTest {
    private final ApprovalRequestRepository approvals = mock(ApprovalRequestRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final EmailService mail = mock(EmailService.class);
    private final ApprovalRequestServiceImpl service = new ApprovalRequestServiceImpl(approvals,
            mock(CreditRequestRepository.class), mock(DealerRepository.class), mock(BranchRepository.class),
            mock(RxOrderRepository.class), mock(WarrantyRequestRepository.class),
            mock(vn.ipoms.repository.warranty.WarrantyTicketRepository.class), mock(OrderStateMachineService.class),
            mock(UserRepository.class), mock(StaleRequestCloser.class), mail, mock(AttachmentRepository.class),
            mock(CodeGeneratorService.class), encoder, mock(SalesAssignmentRepository.class),
            mock(SystemParameterService.class));

    @Test
    void approvingNewDealerEnablesTemporaryPasswordAndSendsItAfterCommit() {
        var account = User.builder().email("dealer@example.test").passwordHash("old-hash")
                .status(UserAccountStatus.LOCKED).build();
        var dealer = dealer(DealerStatus.PENDING_APPROVAL, account);
        var request = pending(ApprovalRequestType.NEW_DEALER_TERMS, dealer);
        when(encoder.encode(anyString())).thenReturn("new-hash");
        approve(request, () -> {
            assertThat(dealer.getStatus()).isEqualTo(DealerStatus.ACTIVE);
            assertThat(account.getStatus()).isEqualTo(UserAccountStatus.ACTIVE);
            assertThat(account.isMustChangePassword()).isTrue();
            assertThat(account.getPasswordHash()).isEqualTo("new-hash");
            verifyNoInteractions(mail);
        });
        verify(mail).send(eq("dealer@example.test"), anyString(), contains("Mật khẩu tạm:"), eq(false));
    }

    @Test
    void dealerDiscountAppliesOnlyTheApprovedDefault() {
        var dealer = dealer(DealerStatus.ACTIVE, null);
        var request = pending(ApprovalRequestType.DEALER_DISCOUNT, dealer);
        request.setCurrentDiscountPct(new BigDecimal("45"));
        approve(request, () -> {
            assertThat(dealer.getDefaultDiscountPct()).isEqualByComparingTo("65");
            assertThat(request.getCurrentDiscountPct()).isEqualByComparingTo("45");
        });
        verifyNoInteractions(encoder, mail);
    }

    private Dealer dealer(DealerStatus status, User account) {
        return Dealer.builder().id(7L).codeStatus(DealerCodeStatus.TO_VERIFY)
                .status(status).headOfficeUser(account).defaultDiscountPct(new BigDecimal("45")).build();
    }

    private ApprovalRequest pending(ApprovalRequestType type, Dealer dealer) {
        return ApprovalRequest.builder().id(4L).version(0).requestType(type).dealer(dealer)
                .requestedValue(new BigDecimal("65")).status(ApprovalStatus.PENDING).build();
    }

    @SuppressWarnings("unchecked")
    private void approve(ApprovalRequest request, Runnable beforeCommit) {
        when(approvals.findById(4L)).thenReturn(Optional.of(request));
        when(approvals.saveAndFlush(request)).thenReturn(request);
        when(approvals.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());
        var review = new ReviewApprovalRequest();
        review.setVersion(0);
        var principal = UserPrincipal.builder().id(1L).username("director").authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThat(service.approve(4L, review).status()).isEqualTo(ApprovalStatus.APPROVED);
            beforeCommit.run();
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            SecurityContextHolder.clearContext();
        }
    }
}
