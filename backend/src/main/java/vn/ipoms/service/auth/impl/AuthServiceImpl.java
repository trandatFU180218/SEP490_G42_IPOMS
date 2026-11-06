package vn.ipoms.service.auth.impl;

import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.security.CustomUserDetailsService;
import vn.ipoms.security.JwtTokenProvider;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.auth.AuthService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String TOKEN_TYPE = "Bearer";
    private static final String ACTIVE = "ACTIVE";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;

    // TODO: count failed attempts and lock the account (user.failed_attempts / locked_until),
    //  and record login events in auth_event, for both login methods.

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String login = request.getLogin().trim();
        User user = (login.contains("@")
                ? userRepository.findByEmailIgnoreCase(login)
                : userRepository.findByUserName(login))
                .filter(u -> passwordEncoder.matches(request.getPassword(), u.getHashPassword()))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));
        return signIn(user);
    }

    @Override
    @Transactional
    public AuthResponse loginWithPin(PinLoginRequest request) {
        User user = userRepository.findByEmployeeEmployeeCode(request.getEmployeeCode().trim())
                .filter(u -> u.getEmployee().getPinHash() != null
                        && passwordEncoder.matches(request.getPin(), u.getEmployee().getPinHash()))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_CREDENTIALS));
        if (!ACTIVE.equals(user.getEmployee().getStatus())) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
        return signIn(user);
    }

    /** Credentials are already verified; checks the account state and issues the token. */
    private AuthResponse signIn(User user) {
        UserPrincipal principal = userDetailsService.toPrincipal(user);
        if (!principal.isEnabled()) {
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }
        user.setLastLoginAt(DateTimeUtils.now());

        Set<String> roles = user.getRoles().stream()
                .map(Role::getRoleName)
                .collect(Collectors.toUnmodifiableSet());
        Employee employee = user.getEmployee();
        return AuthResponse.builder()
                .accessToken(jwtTokenProvider.generateToken(principal))
                .tokenType(TOKEN_TYPE)
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .userId(user.getId())
                .userName(user.getUserName())
                .fullName(user.getFullName())
                .roles(roles)
                .dealerId(principal.getDealerId())
                .branchId(principal.getBranchId())
                .employeeId(employee != null ? employee.getId() : null)
                .build();
    }
}
