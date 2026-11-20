package vn.ipoms.service.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.dto.request.account.AccountActionRequest;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.mail.EmailService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.service.account.impl.UserAccountServiceImpl;

import java.util.HashSet;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAccountServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;

    @InjectMocks private UserAccountServiceImpl service;

    @Test
    void resetPinReturnsItOnceWithoutChangingStatusOrRevokingWebSessions() {
        var user = User.builder().id(7L).version(3).status(UserAccountStatus.INACTIVE).build();
        var employee = vn.ipoms.entity.account.Employee.builder().employeeCode("NV-7").pinHash("old-hash").build();
        var request = new AccountActionRequest();
        request.setVersion(3);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(employeeRepository.existsByUserId(7L)).thenReturn(true);
        when(employeeRepository.findByUserId(7L)).thenReturn(Optional.of(employee));
        when(passwordEncoder.encode(matches("\\d{6}"))).thenReturn("new-hash");

        var result = service.resetPin(7L, request);

        assertThat(result.employeeCode()).isEqualTo("NV-7");
        assertThat(result.pin()).matches("\\d{6}");
        assertThat(employee.getPinHash()).isEqualTo("new-hash");
        assertThat(user.getStatus()).isEqualTo(UserAccountStatus.INACTIVE);
        assertThat(user.getAuthValidAfter()).isNull();
        assertThat(user.getStationAuthValidAfter()).isNotNull();
        verifyNoInteractions(emailService);
    }

    @Test
    void deactivateRejectsLastActiveAdministrator() {
        Role admin = Role.builder().id(10L).code("ADMIN").name("System Admin")
                .defaultRole(true).active(true).build();
        User user = User.builder().id(7L).username("admin").status(UserAccountStatus.ACTIVE)
                .version(3).userRoles(new HashSet<>()).build();
        user.getUserRoles().add(UserRole.builder().id(new UserRoleId(7L, 10L))
                .user(user).role(admin).build());
        AccountActionRequest request = new AccountActionRequest();
        request.setVersion(3);
        request.setReason("Attempted administrator deactivation");

        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(employeeRepository.existsByUserId(7L)).thenReturn(true);
        when(userRepository.countActiveUsersWithBaseRole(UserAccountStatus.ACTIVE, 10L)).thenReturn(1L);

        assertThatThrownBy(() -> service.deactivate(7L, request))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.LAST_ADMIN_PROTECTED);
        verify(userRepository, never()).saveAndFlush(user);
    }
}
