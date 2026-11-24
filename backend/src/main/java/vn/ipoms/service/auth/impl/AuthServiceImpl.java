package vn.ipoms.service.auth.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.ChangePasswordRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.request.auth.UpdatePersonalProfileRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.dto.response.auth.PersonalProfileResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.security.CustomUserDetailsService;
import vn.ipoms.security.JwtTokenProvider;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.auth.AuthService;
import vn.ipoms.util.DateTimeUtils;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final BranchRepository branchRepository;
    private final DealerRepository dealerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;

    // TODO: count failed attempts and lock the account (user_account.failed_login_count / locked_until),
    //  and record login events in auth_event, for both login methods.

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String login = request.getLogin().trim();
        User user = (login.contains("@")
                ? userRepository.findByEmailIgnoreCase(login)
                : userRepository.findByUsername(login))
                .filter(u -> passwordEncoder.matches(request.getPassword(), u.getPasswordHash()))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));
        return signIn(user, employeeRepository.findByUserId(user.getId()).orElse(null), false);
    }

    /** Station login with employee code + PIN; the employee must have a web account. */
    @Override
    @Transactional
    public AuthResponse loginWithPin(PinLoginRequest request) {
        Employee employee = employeeRepository.findByEmployeeCode(request.getEmployeeCode().trim())
                .filter(e -> e.getUser() != null && e.getPinHash() != null
                        && passwordEncoder.matches(request.getPin(), e.getPinHash()))
                .filter(e -> e.getStatus() == ActiveStatus.ACTIVE)
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));
        return signIn(employee.getUser(), employee, true);
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User user = lockCurrentUser();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (request.newPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || request.newPassword().equals(request.currentPassword())) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setAuthValidAfter(DateTimeUtils.now().withNano(0).plusSeconds(1));
    }

    @Override
    @Transactional
    public void logout() {
        lockCurrentUser().setAuthValidAfter(DateTimeUtils.now().withNano(0).plusSeconds(1));
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalProfileResponse getPersonalProfile() {
        User user = SecurityUtils.getCurrentUserId()
                .flatMap(userRepository::findById)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        return toPersonalProfile(user);
    }

    @Override
    @Transactional
    public PersonalProfileResponse updatePersonalProfile(UpdatePersonalProfileRequest request) {
        User user = lockCurrentUser();
        if (!Objects.equals(user.getVersion(), request.version())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        user.setPhone(request.phone().strip());
        userRepository.flush();
        return toPersonalProfile(user);
    }

    private PersonalProfileResponse toPersonalProfile(User user) {
        Employee employee = employeeRepository.findByUserId(user.getId()).orElse(null);
        Branch branch = branchRepository.findByUserId(user.getId()).orElse(null);
        Dealer dealer = branch == null
                ? dealerRepository.findByHeadOfficeUserId(user.getId()).orElse(null)
                : null;

        return new PersonalProfileResponse(
                employee == null ? null : employee.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getPhone(),
                userDetailsService.roleCodes(user).stream().sorted().toList(),
                employee == null ? null : employee.getEmployeeCode(),
                employee == null ? null : employee.getDepartment(),
                branch != null ? branch.getName() : dealer != null ? dealer.getName() : null,
                branch != null ? branch.getBranchCode() : dealer != null ? dealer.getDealerCode() : null,
                branch != null ? branch.getAddress() : dealer != null ? dealer.getAddress() : null,
                user.getVersion());
    }

    private User lockCurrentUser() {
        return SecurityUtils.getCurrentUserId().flatMap(userRepository::findByIdForUpdate)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    /** Credentials are already verified; checks the account state and issues the token. */
    private AuthResponse signIn(User user, Employee employee, boolean station) {
        UserPrincipal principal = userDetailsService.toPrincipal(user);
        if (!principal.isEnabled()) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
        user.setLastLoginAt(DateTimeUtils.now());

        return AuthResponse.builder()
                .accessToken(jwtTokenProvider.generateToken(principal, station))
                .tokenType(TOKEN_TYPE)
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .userName(user.getUsername())
                .fullName(employee != null ? employee.getFullName() : user.getUsername())
                .roles(userDetailsService.roleCodes(user))
                .dealerId(principal.getDealerId())
                .branchId(principal.getBranchId())
                .employeeId(employee != null ? employee.getId() : null)
                .mustChangePassword(user.isMustChangePassword())
                .build();
    }
}
