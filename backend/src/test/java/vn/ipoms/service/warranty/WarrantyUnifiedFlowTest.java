package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.service.warranty.impl.WarrantyRequestServiceImpl;

/**
 * UC-QC-05 in the unified warranty flow (file 00 §5, update 03/12/2026): version check, repeat-claim rule
 * GBR-CS-02, mandatory reject reason, and the free "-BH" order made in the QC transaction.
 */
@ExtendWith(MockitoExtension.class)
class WarrantyUnifiedFlowTest {

    private static final long ITEM_ID = 100L;

    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private RxOrderService rxOrderService;

    @InjectMocks private WarrantyRequestServiceImpl service;

    @BeforeEach
    void signInAsQc() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_QC"));
        var principal = UserPrincipal.builder().id(1L).username("qc").authorities(authorities).build();
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(principal, "n/a", authorities));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void staleVersionIsRefusedWithoutChangingTheRequest() {
        WarrantyRequest claim = awaitingQc(9L, WarrantyEye.R, OldLensStatus.NOT_SENT, 3);
        when(warrantyRequestRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(claim));

        assertThatThrownBy(() -> service.qcInspectClaim(9L, verdict(WarrantyResult.FREE, 2, null)))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode())
                .isEqualTo(ErrorCode.STALE_DATA);
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.AWAITING_QC);
        verify(rxOrderService, never()).createFreeWarrantyOrder(anyLong(), anyLong());
    }

    @Test
    void repeatClaimCannotBeFreeBeforeTheOldLensIsAtTheLab() {
        WarrantyRequest claim = awaitingQc(9L, WarrantyEye.R, OldLensStatus.NOT_SENT, 0);
        WarrantyRequest earlierRejected = sibling(5L, WarrantyEye.BOTH);
        when(warrantyRequestRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(claim));
        when(warrantyRequestRepository.findNonCancelledByOrderItemIds(anyCollection()))
                .thenReturn(List.of(earlierRejected, claim));

        assertThatThrownBy(() -> service.qcInspectClaim(9L, verdict(WarrantyResult.FREE, 0, null)))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode())
                .isEqualTo(ErrorCode.WARRANTY_OLD_LENS_REQUIRED_FOR_FREE);
        verify(rxOrderService, never()).createFreeWarrantyOrder(anyLong(), anyLong());
    }

    @Test
    void rejectionNeedsAReason() {
        WarrantyRequest claim = awaitingQc(9L, WarrantyEye.L, OldLensStatus.NOT_SENT, 0);
        when(warrantyRequestRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(claim));

        assertThatThrownBy(() -> service.qcInspectClaim(9L, verdict(WarrantyResult.REJECTED, 0, "   ")))
                .isInstanceOf(AppException.class)
                .extracting(error -> ((AppException) error).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.AWAITING_QC);
    }

    @Test
    void freeVerdictMakesTheWarrantyOrderInTheSameTransaction() {
        WarrantyRequest claim = awaitingQc(9L, WarrantyEye.L, OldLensStatus.NOT_SENT, 0);
        when(warrantyRequestRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(claim));
        when(warrantyRequestRepository.findNonCancelledByOrderItemIds(anyCollection())).thenReturn(List.of(claim));
        when(employeeRepository.findByUserId(anyLong())).thenReturn(Optional.of(Employee.builder().id(7L).build()));
        // The order cannot be made: the error reaches the caller, so the transaction rolls the QC result back.
        when(rxOrderService.createFreeWarrantyOrder(eq(9L), anyLong()))
                .thenThrow(new AppException(ErrorCode.BAD_REQUEST));

        assertThatThrownBy(() -> service.qcInspectClaim(9L, verdict(WarrantyResult.FREE, 0, null)))
                .isInstanceOf(AppException.class);
        assertThat(claim.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.APPROVED_FREE);
        verify(rxOrderService).createFreeWarrantyOrder(eq(9L), anyLong());
    }

    @Test
    void repeatClaimCountsOnlyEarlierRequestsOnAnOverlappingEye() {
        WarrantyRequest claim = awaitingQc(9L, WarrantyEye.R, OldLensStatus.NOT_SENT, 0);

        assertThat(WarrantyRequestServiceImpl.isRepeatClaim(claim, List.of(sibling(5L, WarrantyEye.L))))
                .as("other eye").isFalse();
        assertThat(WarrantyRequestServiceImpl.isRepeatClaim(claim, List.of(sibling(12L, WarrantyEye.R))))
                .as("later request").isFalse();
        assertThat(WarrantyRequestServiceImpl.isRepeatClaim(claim, List.of(sibling(5L, WarrantyEye.R))))
                .as("same eye, earlier").isTrue();
        assertThat(WarrantyRequestServiceImpl.isRepeatClaim(claim, List.of(sibling(5L, WarrantyEye.BOTH))))
                .as("both eyes, earlier").isTrue();
    }

    private static WarrantyRequest awaitingQc(Long id, WarrantyEye eye, OldLensStatus oldLens, int version) {
        return WarrantyRequest.builder()
                .id(id)
                .orderItem(OrderItem.builder().id(ITEM_ID).build())
                .eye(eye)
                .oldLensStatus(oldLens)
                .requestStatus(WarrantyRequestStatus.ACCEPTED)
                .processingStatus(WarrantyProcessingStatus.AWAITING_QC)
                .version(version)
                .build();
    }

    private static WarrantyRequest sibling(Long id, WarrantyEye eye) {
        return WarrantyRequest.builder()
                .id(id)
                .orderItem(OrderItem.builder().id(ITEM_ID).build())
                .eye(eye)
                .requestStatus(WarrantyRequestStatus.ACCEPTED)
                .processingStatus(WarrantyProcessingStatus.REJECTED)
                .build();
    }

    private static QcInspectClaimRequest verdict(WarrantyResult result, int version, String rejectReason) {
        return QcInspectClaimRequest.builder()
                .qcConclusion("Coating crazing confirmed on the lensmeter bench")
                .faultAttribution("FACTORY")
                .result(result)
                .rejectReason(rejectReason)
                .version(version)
                .build();
    }
}
