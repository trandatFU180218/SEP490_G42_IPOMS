package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.audit.DealerAuditHistoryReader;
import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.dealer.impl.DealerServiceImpl;

/** Regression tests of the Accountant dealer use cases (UC-AC-02, 03, 04, 14). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountantDealerRegressionTest {
    @Mock private DealerRepository dealerRepository;
    @Mock private vn.ipoms.repository.dealer.BranchRepository branchRepository;
    @Mock private vn.ipoms.repository.dealer.SalesAssignmentRepository salesAssignmentRepository;
    @Mock private vn.ipoms.mapper.dealer.DealerMapper dealerMapper;
    @Mock private vn.ipoms.service.finance.CreditCalculationService creditCalculationService;
    @Mock private DealerAuditHistoryReader dealerAuditHistoryReader;
    @Mock private vn.ipoms.repository.common.AttachmentRepository attachmentRepository;
    @Mock private vn.ipoms.repository.account.UserRepository userRepository;
    @Mock private vn.ipoms.repository.account.EmployeeRepository employeeRepository;
    @InjectMocks private DealerServiceImpl service;

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private static void signInAccountant() {
        signIn("ACCOUNTANT");
    }

    private static void signIn(String role) {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var principal = UserPrincipal.builder().id(5L).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    /** UC-AC-03 Exc 6.1 / 6.2: a deactivated dealer and a stale version are told apart by two error codes. */
    @Test
    void inactiveAndStaleDealerGiveTwoDifferentCodes() {
        signInAccountant();
        Dealer inactive = Dealer.builder().id(7L).status(DealerStatus.INACTIVE).version(1)
                .creditLimit(BigDecimal.TEN).build();
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(inactive));
        var request = new UpdateCreditTermsRequest();
        request.setCreditLimit(BigDecimal.valueOf(20_000_000));
        request.setReason("r");
        request.setVersion(1);
        assertThatThrownBy(() -> service.updateCreditTerms(7L, request)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.DEALER_STATUS_NOT_ALLOWED);

        Dealer active = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).version(2)
                .creditLimit(BigDecimal.TEN).build();
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(active));
        assertThatThrownBy(() -> service.updateCreditTerms(7L, request)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.STALE_DATA);
    }

    /** UC-AC-02 History: each Sales reassignment is a change row with who, when, old Sales, new Sales and reason. */
    @Test
    void salesReassignmentsAreHistoryRows() {
        Employee first = Employee.builder().id(1L).fullName("Sales A").build();
        Employee second = Employee.builder().id(2L).fullName("Sales B").build();
        User accountant = User.builder().id(5L).username("acc").build();
        SalesAssignment initial = SalesAssignment.builder().salesEmployee(first)
                .startAt(LocalDateTime.of(2026, 11, 1, 8, 0)).endAt(LocalDateTime.of(2026, 12, 1, 9, 0)).build();
        SalesAssignment reassigned = SalesAssignment.builder().salesEmployee(second).assignedBy(accountant)
                .startAt(LocalDateTime.of(2026, 12, 1, 9, 0)).reason("Region change").build();

        var rows = DealerAuditHistoryReader.salesReassignments(List.of(reassigned, initial));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).action()).isEqualTo("SALES_REASSIGNED");
        assertThat(rows.get(0).by()).isEqualTo("acc");
        assertThat(rows.get(0).at()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(rows.get(0).oldValue()).isEqualTo("Sales A");
        assertThat(rows.get(0).newValue()).isEqualTo("Sales B");
        assertThat(rows.get(0).reason()).isEqualTo("Region change");
        assertThat(rows.get(1).oldValue()).isNull();
        assertThat(rows.get(1).by()).isEqualTo("SYSTEM");
    }

    /** UC-AC-02 step 2.2: the Director reads the whole Credit tab, debt note included (read only). */
    @Test
    void directorReadsTheDebtNote() {
        signIn("DIRECTOR");
        Dealer dealer = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).debtNote("Adjusted in MISA").build();
        when(dealerRepository.existsById(7L)).thenReturn(true);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerMapper.toResponse(dealer)).thenReturn(new vn.ipoms.dto.response.dealer.DealerResponse());
        when(creditCalculationService.calculate(7L, false)).thenReturn(
                vn.ipoms.dto.response.dealer.CreditStatusResponse.builder().build());

        assertThat(service.getDealer(7L).getDebtNote()).isEqualTo("Adjusted in MISA");
    }

    /** UC-AC-14 precondition: a dealer whose code is already Verified cannot get another official code. */
    @Test
    void alreadyVerifiedDealerIsNotSavedAgain() {
        signInAccountant();
        Dealer dealer = Dealer.builder().id(7L).dealerCode("41001")
                .codeStatus(vn.ipoms.entity.enums.DealerCodeStatus.VERIFIED).status(DealerStatus.ACTIVE).version(3).build();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        var request = new vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest();
        request.setOfficialCode("55555");
        request.setVersion(3);

        assertThatThrownBy(() -> service.verifyDealerCode(7L, request)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.DEALER_CODE_VERIFIED);
        org.mockito.Mockito.verify(dealerRepository, org.mockito.Mockito.never()).saveAndFlush(
                org.mockito.ArgumentMatchers.any());
        assertThat(dealer.getDealerCode()).isEqualTo("41001");
    }

    /** UC-AC-14 step 8: the verifier and the time are saved with the official code and returned in the response. */
    @Test
    void verificationRecordsWhoAndWhen() {
        signInAccountant();
        Dealer dealer = Dealer.builder().id(7L).dealerCode("TMP00001").status(DealerStatus.ACTIVE).version(3).build();
        User accountant = User.builder().id(5L).username("acc").build();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.saveAndFlush(dealer)).thenReturn(dealer);
        when(userRepository.getReferenceById(5L)).thenReturn(accountant);
        when(dealerMapper.toResponse(dealer)).thenAnswer(call -> new vn.ipoms.mapper.dealer.DealerMapperImpl()
                .toResponse(call.getArgument(0)));
        when(creditCalculationService.calculate(7L, false)).thenReturn(
                vn.ipoms.dto.response.dealer.CreditStatusResponse.builder().build());
        var request = new vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest();
        request.setOfficialCode("41001");
        request.setVersion(3);

        var response = service.verifyDealerCode(7L, request);

        assertThat(dealer.getVerifiedBy()).isSameAs(accountant);
        assertThat(dealer.getVerifiedAt()).isNotNull();
        assertThat(response.getVerifiedBy()).isEqualTo("acc");
        assertThat(response.getVerifiedAt()).isEqualTo(dealer.getVerifiedAt());
    }

    /** UC-AC-02 General tab: the Accountant and the Director see the Sales who created the dealer and when. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"ACCOUNTANT", "DIRECTOR"})
    void financeStaffSeeTheCreatorOfTheDealer(String role) {
        signIn(role);
        Dealer dealer = Dealer.builder().id(7L).status(DealerStatus.ACTIVE).build();
        dealer.setCreatedBy(31L);
        var mapped = new vn.ipoms.dto.response.dealer.DealerResponse();
        mapped.setCreatedAt(LocalDateTime.of(2026, 11, 2, 9, 30));
        when(dealerRepository.existsById(7L)).thenReturn(true);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerMapper.toResponse(dealer)).thenReturn(mapped);
        when(creditCalculationService.calculate(7L, false)).thenReturn(
                vn.ipoms.dto.response.dealer.CreditStatusResponse.builder().build());
        when(employeeRepository.findByUserId(31L)).thenReturn(Optional.of(
                Employee.builder().id(3L).fullName("Sales A").build()));

        var response = service.getDealer(7L);

        assertThat(response.getCreatedBy()).isEqualTo("Sales A");
        assertThat(response.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 11, 2, 9, 30));
    }
}
