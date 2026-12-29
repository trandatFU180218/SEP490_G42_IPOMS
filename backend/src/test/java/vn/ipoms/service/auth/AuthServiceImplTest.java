package vn.ipoms.service.auth;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.dto.request.auth.ChangePasswordRequest;
import vn.ipoms.dto.request.auth.LoginRequest;
import vn.ipoms.dto.request.auth.PinLoginRequest;
import vn.ipoms.dto.request.auth.UpdatePersonalProfileRequest;
import vn.ipoms.dto.response.auth.AuthResponse;
import vn.ipoms.dto.response.auth.PersonalProfileResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.RefreshToken;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RefreshTokenRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.security.CustomUserDetailsService;
import vn.ipoms.security.JwtTokenProvider;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.auth.impl.AuthServiceImpl;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests of AuthServiceImpl; the UTC ids match sheet "AuthServiceImpl" of Report 5.1. */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 9, 0);
    private static final LocalDateTime SESSIONS_VALID_AFTER = LocalDateTime.of(2026, 12, 12, 9, 0, 1);
    private static final String PASSWORD = "Dealer@123";
    private static final String PASSWORD_HASH = "password-hash";
    private static final String OLD_TOKEN = "refresh-token-1";

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private EntityManager entityManager;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private DealerRepository dealerRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private CustomUserDetailsService userDetailsService;

    @InjectMocks private AuthServiceImpl service;

    private MockedStatic<DateTimeUtils> clock;
    private User dealerUser;
    private User staffUser;
    private Employee employee;
    private RefreshToken storedToken;

    @BeforeEach
    void setUp() {
        clock = Mockito.mockStatic(DateTimeUtils.class, Mockito.CALLS_REAL_METHODS);
        clock.when(DateTimeUtils::now).thenReturn(NOW);

        dealerUser = User.builder().id(1L).username("dealer").email("dealer@ipoms.vn").phone("0901234567")
                .passwordHash(PASSWORD_HASH).mustChangePassword(true).version(2).build();
        staffUser = User.builder().id(5L).username("sales01").email("sales01@ipoms.vn").phone("0907654321")
                .version(4).build();
        employee = Employee.builder().id(8L).user(staffUser).employeeCode("W001").fullName("Nguyen Van An")
                .department("Sales").pinHash("pin-hash").build();
        storedToken = RefreshToken.builder().id(50L).user(staffUser).tokenHash(sha256(OLD_TOKEN))
                .createdAt(storedAt(LocalDateTime.of(2026, 12, 10, 9, 0)))
                .expiresAt(LocalDateTime.of(2026, 12, 17, 9, 0))
                .build();
    }

    @AfterEach
    void tearDown() {
        clock.close();
        SecurityContextHolder.clearContext();
    }

    // ---- login ----

    @Test
    @DisplayName("UTC001 login: correct username and password")
    void loginWithUsernameStartsSession() {
        when(userRepository.findByUsername("dealer")).thenReturn(Optional.of(dealerUser));
        givenPasswordMatches(PASSWORD);
        givenDealerCanSignIn();

        assertDealerSession(service.login(loginRequest("dealer", PASSWORD)));

        verify(entityManager).refresh(dealerUser, LockModeType.PESSIMISTIC_WRITE);
        verify(userRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    @DisplayName("UTC002 login: correct email and password")
    void loginWithEmailStartsSession() {
        when(userRepository.findByEmailIgnoreCase("dealer@ipoms.vn")).thenReturn(Optional.of(dealerUser));
        givenPasswordMatches(PASSWORD);
        givenDealerCanSignIn();

        assertDealerSession(service.login(loginRequest("dealer@ipoms.vn", PASSWORD)));

        verify(userRepository, never()).findByUsername(any());
    }

    @Test
    @DisplayName("UTC003 login: wrong password")
    void loginRejectsWrongPassword() {
        when(userRepository.findByUsername("dealer")).thenReturn(Optional.of(dealerUser));

        assertError(() -> service.login(loginRequest("dealer", "wrong")), ErrorCode.INVALID_CREDENTIALS);

        assertNoSignIn(dealerUser);
    }

    @Test
    @DisplayName("UTC004 login: unknown username")
    void loginRejectsUnknownUsername() {
        assertError(() -> service.login(loginRequest("ghost", PASSWORD)), ErrorCode.INVALID_CREDENTIALS);

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC005 login: inactive account")
    void loginRejectsInactiveAccount() {
        dealerUser.setStatus(UserAccountStatus.INACTIVE);
        when(userRepository.findByUsername("dealer")).thenReturn(Optional.of(dealerUser));
        givenPasswordMatches(PASSWORD);
        when(userDetailsService.toPrincipal(dealerUser)).thenReturn(principal(dealerUser, 3L, false));

        assertError(() -> service.login(loginRequest("dealer", PASSWORD)), ErrorCode.INVALID_CREDENTIALS);

        assertNoSignIn(dealerUser);
    }

    // UTC006 and UTC008 (account lockout, GBR-AU-03) have no test: the lockout is not implemented yet.

    @Test
    @DisplayName("UTC007 login: four wrong passwords, then the correct one")
    void loginSucceedsAfterFourFailures() {
        when(userRepository.findByUsername("dealer")).thenReturn(Optional.of(dealerUser));
        givenPasswordMatches(PASSWORD);
        givenDealerCanSignIn();

        for (int attempt = 1; attempt <= 4; attempt++) {
            assertError(() -> service.login(loginRequest("dealer", "wrong")), ErrorCode.INVALID_CREDENTIALS);
        }

        assertDealerSession(service.login(loginRequest("dealer", PASSWORD)));
    }

    // ---- loginWithPin ----

    @Test
    @DisplayName("UTC009 loginWithPin: correct employee code and PIN")
    void loginWithPinStartsStationSession() {
        when(employeeRepository.findByEmployeeCode("W001")).thenReturn(Optional.of(employee));
        when(passwordEncoder.matches("1234", "pin-hash")).thenReturn(true);
        UserPrincipal principal = principal(staffUser, null, true);
        when(userDetailsService.toPrincipal(staffUser)).thenReturn(principal);
        when(userDetailsService.roleCodes(staffUser)).thenReturn(Set.of("WORKER"));
        when(jwtTokenProvider.generateToken(principal, true)).thenReturn("station-token-1");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(3_600_000L);

        AuthResponse response = service.loginWithPin(pinRequest("W001", "1234"));

        assertThat(response.getAccessToken()).isEqualTo("station-token-1");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(3600L);
        assertThat(response.getUserId()).isEqualTo(5L);
        assertThat(response.getFullName()).isEqualTo("Nguyen Van An");
        assertThat(response.getRoles()).containsExactly("WORKER");
        assertThat(response.getEmployeeId()).isEqualTo(8L);
        assertThat(staffUser.getLastLoginAt()).isEqualTo(NOW);
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC010 loginWithPin: inactive employee")
    void loginWithPinRejectsInactiveEmployee() {
        employee.setStatus(ActiveStatus.INACTIVE);
        when(passwordEncoder.matches("1234", "pin-hash")).thenReturn(true);

        assertPinRejected("1234");
    }

    @Test
    @DisplayName("UTC011 loginWithPin: employee without a login account")
    void loginWithPinRejectsEmployeeWithoutAccount() {
        employee.setUser(null);

        assertPinRejected("1234");
    }

    @Test
    @DisplayName("UTC012 loginWithPin: unknown employee code")
    void loginWithPinRejectsUnknownEmployeeCode() {
        assertError(() -> service.loginWithPin(pinRequest("W999", "1234")), ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("UTC013 loginWithPin: employee without a PIN")
    void loginWithPinRejectsEmployeeWithoutPin() {
        employee.setPinHash(null);

        assertPinRejected("1234");
    }

    @Test
    @DisplayName("UTC014 loginWithPin: wrong PIN")
    void loginWithPinRejectsWrongPin() {
        assertPinRejected("9999");
    }

    // ---- changePassword ----

    @Test
    @DisplayName("UTC015 changePassword: valid new password")
    void changePasswordSavesNewPassword() {
        assertPasswordChanged("NewPass123");
    }

    @Test
    @DisplayName("UTC016 changePassword: wrong current password")
    void changePasswordRejectsWrongCurrentPassword() {
        givenSignedInDealerForUpdate();

        assertError(() -> service.changePassword(new ChangePasswordRequest("wrong", "NewPass123")),
                ErrorCode.INVALID_CREDENTIALS);

        assertPasswordUnchanged();
    }

    @Test
    @DisplayName("UTC017 changePassword: new password equals the current one")
    void changePasswordRejectsSamePassword() {
        givenSignedInDealerForUpdate();
        givenPasswordMatches(PASSWORD);

        assertError(() -> service.changePassword(new ChangePasswordRequest(PASSWORD, PASSWORD)),
                ErrorCode.BAD_REQUEST);

        assertPasswordUnchanged();
    }

    @Test
    @DisplayName("UTC018 changePassword: new password of exactly 72 bytes")
    void changePasswordAcceptsSeventyTwoBytes() {
        assertPasswordChanged("A1" + "b".repeat(70));
    }

    @Test
    @DisplayName("UTC019 changePassword: new password of 74 bytes in 37 characters")
    void changePasswordRejectsMoreThanSeventyTwoBytes() {
        givenSignedInDealerForUpdate();
        givenPasswordMatches(PASSWORD);

        assertError(() -> service.changePassword(new ChangePasswordRequest(PASSWORD, "\u0111".repeat(37))),
                ErrorCode.BAD_REQUEST);

        assertPasswordUnchanged();
    }

    @Test
    @DisplayName("UTC020 changePassword: not signed in")
    void changePasswordRequiresSignIn() {
        assertError(() -> service.changePassword(new ChangePasswordRequest(PASSWORD, "NewPass123")),
                ErrorCode.UNAUTHORIZED);
    }

    // ---- logout ----

    @Test
    @DisplayName("UTC021 logout: earlier sessions are ended")
    void logoutEndsEarlierSessions() {
        givenSignedInDealerForUpdate();

        service.logout();

        assertThat(dealerUser.getAuthValidAfter()).isEqualTo(SESSIONS_VALID_AFTER);
    }

    // ---- refresh ----

    @Test
    @DisplayName("UTC022 refresh: valid token is revoked and replaced, expiry is kept")
    void refreshReplacesValidToken() {
        givenStoredToken();
        givenStaffCanRefresh();

        assertTokenReplaced(service.refresh(OLD_TOKEN));
    }

    @Test
    @DisplayName("UTC023 refresh: revoked token is rejected")
    void refreshRejectsRevokedToken() {
        givenStoredToken();
        givenStaffPrincipal(true);
        LocalDateTime revokedAt = LocalDateTime.of(2026, 12, 11, 9, 0);
        storedToken.setRevokedAt(revokedAt);

        assertRefreshRejected(OLD_TOKEN);

        assertThat(storedToken.getRevokedAt()).isEqualTo(revokedAt);
    }

    @Test
    @DisplayName("UTC024 refresh: token expiring exactly now is rejected")
    void refreshRejectsTokenExpiringNow() {
        givenStoredToken();
        givenStaffPrincipal(true);
        storedToken.setExpiresAt(NOW);

        assertRefreshRejected(OLD_TOKEN);
    }

    @Test
    @DisplayName("UTC025 refresh: null token")
    void refreshRejectsNullToken() {
        assertRefreshRejected(null);
    }

    @Test
    @DisplayName("UTC026 refresh: blank token")
    void refreshRejectsBlankToken() {
        assertRefreshRejected("   ");
    }

    @Test
    @DisplayName("UTC027 refresh: unknown token")
    void refreshRejectsUnknownToken() {
        assertRefreshRejected("unknown-token");
    }

    @Test
    @DisplayName("UTC028 refresh: the owner of the token no longer exists")
    void refreshRejectsMissingUser() {
        when(refreshTokenRepository.findUserIdByTokenHash(sha256(OLD_TOKEN))).thenReturn(Optional.of(5L));

        assertRefreshRejected(OLD_TOKEN);
    }

    @Test
    @DisplayName("UTC029 refresh: the token is deleted while the request is running")
    void refreshRejectsTokenDeletedMeanwhile() {
        when(refreshTokenRepository.findUserIdByTokenHash(sha256(OLD_TOKEN))).thenReturn(Optional.of(5L));
        when(userRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(staffUser));

        assertRefreshRejected(OLD_TOKEN);
    }

    @Test
    @DisplayName("UTC030 refresh: inactive account")
    void refreshRejectsInactiveAccount() {
        givenStoredToken();
        givenStaffPrincipal(false);
        staffUser.setStatus(UserAccountStatus.INACTIVE);

        assertRefreshRejected(OLD_TOKEN);
    }

    @Test
    @DisplayName("UTC031 refresh: token created before the sessions of the user were ended")
    void refreshRejectsTokenOfEndedSession() {
        givenStoredToken();
        givenStaffPrincipal(true);
        staffUser.setAuthValidAfter(LocalDateTime.of(2026, 12, 10, 9, 0, 1));

        assertRefreshRejected(OLD_TOKEN);
    }

    @Test
    @DisplayName("UTC032 refresh: token created exactly when sessions became valid again")
    void refreshAcceptsTokenCreatedAtSessionLimit() {
        givenStoredToken();
        givenStaffCanRefresh();
        staffUser.setAuthValidAfter(LocalDateTime.of(2026, 12, 10, 9, 0));

        assertTokenReplaced(service.refresh(OLD_TOKEN));
    }

    @Test
    @DisplayName("UTC033 refresh: SHA-256 is not available")
    void refreshFailsWithoutSha256() {
        try (MockedStatic<MessageDigest> digest = Mockito.mockStatic(MessageDigest.class)) {
            digest.when(() -> MessageDigest.getInstance("SHA-256")).thenThrow(new NoSuchAlgorithmException());

            assertThatThrownBy(() -> service.refresh(OLD_TOKEN))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("SHA-256 is unavailable");
        }
        verify(refreshTokenRepository, never()).save(any());
    }

    // ---- getPersonalProfile ----

    @Test
    @DisplayName("UTC034 getPersonalProfile: staff account")
    void profileOfStaffShowsEmployeeData() {
        signIn(staffUser, null);
        when(userRepository.findById(5L)).thenReturn(Optional.of(staffUser));
        when(employeeRepository.findByUserId(5L)).thenReturn(Optional.of(employee));
        when(userDetailsService.roleCodes(staffUser)).thenReturn(Set.of("SALES", "CS"));

        assertThat(service.getPersonalProfile()).isEqualTo(new PersonalProfileResponse(
                "Nguyen Van An", "sales01", "sales01@ipoms.vn", "0907654321", List.of("CS", "SALES"),
                "W001", "Sales", null, null, null, 4));
    }

    @Test
    @DisplayName("UTC035 getPersonalProfile: branch account")
    void profileOfBranchShowsBranchData() {
        signIn(dealerUser, 3L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(dealerUser));
        when(branchRepository.findByUserId(1L)).thenReturn(Optional.of(Branch.builder()
                .id(7L).name("Branch A").branchCode("BR-01").address("12 Le Loi").build()));
        when(userDetailsService.roleCodes(dealerUser)).thenReturn(Set.of("BRANCH"));

        assertThat(service.getPersonalProfile()).isEqualTo(new PersonalProfileResponse(
                null, "dealer", "dealer@ipoms.vn", "0901234567", List.of("BRANCH"),
                null, null, "Branch A", "BR-01", "12 Le Loi", 2));
    }

    @Test
    @DisplayName("UTC036 getPersonalProfile: dealer head office account")
    void profileOfHeadOfficeShowsDealerData() {
        signIn(dealerUser, 3L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(dealerUser));
        givenHeadOfficeProfile();

        assertThat(service.getPersonalProfile()).isEqualTo(headOfficeProfile("0901234567"));
    }

    @Test
    @DisplayName("UTC037 getPersonalProfile: not signed in")
    void profileRequiresSignIn() {
        assertError(() -> service.getPersonalProfile(), ErrorCode.UNAUTHORIZED);
    }

    // ---- updatePersonalProfile ----

    @Test
    @DisplayName("UTC038 updatePersonalProfile: new phone number")
    void updateProfileSavesPhone() {
        givenSignedInDealerForUpdate();
        givenHeadOfficeProfile();

        PersonalProfileResponse response =
                service.updatePersonalProfile(new UpdatePersonalProfileRequest("0912345678", 2));

        assertThat(response).isEqualTo(headOfficeProfile("0912345678"));
        assertThat(dealerUser.getPhone()).isEqualTo("0912345678");
        verify(userRepository).flush();
    }

    @Test
    @DisplayName("UTC039 updatePersonalProfile: the profile was changed by someone else")
    void updateProfileRejectsStaleVersion() {
        givenSignedInDealerForUpdate();

        assertError(() -> service.updatePersonalProfile(new UpdatePersonalProfileRequest("0912345678", 1)),
                ErrorCode.STALE_DATA);

        assertThat(dealerUser.getPhone()).isEqualTo("0901234567");
    }

    @Test
    @DisplayName("UTC040 updatePersonalProfile: not signed in")
    void updateProfileRequiresSignIn() {
        assertError(() -> service.updatePersonalProfile(new UpdatePersonalProfileRequest("0912345678", 2)),
                ErrorCode.UNAUTHORIZED);
    }

    // ---- set-up ----

    private void givenPasswordMatches(String password) {
        when(passwordEncoder.matches(any(), eq(PASSWORD_HASH)))
                .thenAnswer(call -> password.equals(call.getArgument(0)));
    }

    private void givenDealerCanSignIn() {
        UserPrincipal principal = principal(dealerUser, 3L, true);
        when(userDetailsService.toPrincipal(dealerUser)).thenReturn(principal);
        when(userDetailsService.roleCodes(dealerUser)).thenReturn(Set.of("DEALER"));
        when(jwtTokenProvider.generateToken(principal, false)).thenReturn("access-token-1");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(3_600_000L);
    }

    private void givenSignedInDealerForUpdate() {
        signIn(dealerUser, 3L);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(dealerUser));
    }

    private void givenHeadOfficeProfile() {
        when(dealerRepository.findByHeadOfficeUserId(1L)).thenReturn(Optional.of(Dealer.builder()
                .id(3L).name("Sao Mai Optical").dealerCode("SM").address("1 Tran Phu").build()));
        when(userDetailsService.roleCodes(dealerUser)).thenReturn(Set.of("DEALER"));
    }

    private void givenStoredToken() {
        when(refreshTokenRepository.findUserIdByTokenHash(sha256(OLD_TOKEN))).thenReturn(Optional.of(5L));
        when(userRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(staffUser));
        when(refreshTokenRepository.findByTokenHashForUpdate(sha256(OLD_TOKEN)))
                .thenReturn(Optional.of(storedToken));
    }

    private UserPrincipal givenStaffPrincipal(boolean enabled) {
        UserPrincipal principal = principal(staffUser, null, enabled);
        when(userDetailsService.toPrincipal(staffUser)).thenReturn(principal);
        return principal;
    }

    private void givenStaffCanRefresh() {
        UserPrincipal principal = givenStaffPrincipal(true);
        when(employeeRepository.findByUserId(5L)).thenReturn(Optional.of(employee));
        when(userDetailsService.roleCodes(staffUser)).thenReturn(Set.of("SALES"));
        when(jwtTokenProvider.generateToken(principal, false)).thenReturn("access-token-2");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(3_600_000L);
    }

    private static void signIn(User user, Long dealerId) {
        UserPrincipal principal = principal(user, dealerId, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static UserPrincipal principal(User user, Long dealerId, boolean enabled) {
        return UserPrincipal.builder().id(user.getId()).username(user.getUsername()).dealerId(dealerId)
                .enabled(enabled).authorities(List.of()).build();
    }

    private static LoginRequest loginRequest(String login, String password) {
        LoginRequest request = new LoginRequest();
        request.setLogin(login);
        request.setPassword(password);
        return request;
    }

    private static PinLoginRequest pinRequest(String employeeCode, String pin) {
        PinLoginRequest request = new PinLoginRequest();
        request.setEmployeeCode(employeeCode);
        request.setPin(pin);
        return request;
    }

    private static PersonalProfileResponse headOfficeProfile(String phone) {
        return new PersonalProfileResponse(null, "dealer", "dealer@ipoms.vn", phone, List.of("DEALER"),
                null, null, "Sao Mai Optical", "SM", "1 Tran Phu", 2);
    }

    /** created_at is written in the zone of the server, so the test value is converted to that zone. */
    private static LocalDateTime storedAt(LocalDateTime vietnamTime) {
        return LocalDateTime.ofInstant(
                vietnamTime.atZone(AppConstants.ZONE_ID).toInstant(), ZoneId.systemDefault());
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    // ---- checks ----

    private static void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(AppException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }

    private void assertDealerSession(AuthSession session) {
        AuthResponse response = session.authResponse();
        assertThat(response.getAccessToken()).isEqualTo("access-token-1");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(3600L);
        assertThat(response.getUserId()).isEqualTo(1L);
        assertThat(response.getUserName()).isEqualTo("dealer");
        assertThat(response.getFullName()).isEqualTo("dealer");
        assertThat(response.getRoles()).containsExactly("DEALER");
        assertThat(response.getDealerId()).isEqualTo(3L);
        assertThat(response.getEmployeeId()).isNull();
        assertThat(response.isMustChangePassword()).isTrue();
        assertThat(session.refreshTokenMaxAge()).isEqualTo(Duration.ofDays(7));
        assertThat(dealerUser.getLastLoginAt()).isEqualTo(NOW);
        assertRefreshTokenSaved(session, dealerUser, LocalDateTime.of(2026, 12, 19, 9, 0));
    }

    private void assertNoSignIn(User user) {
        assertThat(user.getLastLoginAt()).isNull();
        verify(refreshTokenRepository, never()).save(any());
    }

    private void assertPinRejected(String pin) {
        when(employeeRepository.findByEmployeeCode("W001")).thenReturn(Optional.of(employee));

        assertError(() -> service.loginWithPin(pinRequest("W001", pin)), ErrorCode.INVALID_CREDENTIALS);

        assertThat(staffUser.getLastLoginAt()).isNull();
    }

    private void assertPasswordChanged(String newPassword) {
        givenSignedInDealerForUpdate();
        givenPasswordMatches(PASSWORD);
        when(passwordEncoder.encode(newPassword)).thenReturn("new-password-hash");

        service.changePassword(new ChangePasswordRequest(PASSWORD, newPassword));

        assertThat(dealerUser.getPasswordHash()).isEqualTo("new-password-hash");
        assertThat(dealerUser.isMustChangePassword()).isFalse();
        assertThat(dealerUser.getAuthValidAfter()).isEqualTo(SESSIONS_VALID_AFTER);
    }

    private void assertPasswordUnchanged() {
        assertThat(dealerUser.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(dealerUser.getAuthValidAfter()).isNull();
    }

    private void assertTokenReplaced(AuthSession session) {
        AuthResponse response = session.authResponse();
        assertThat(response.getAccessToken()).isEqualTo("access-token-2");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(3600L);
        assertThat(response.getUserId()).isEqualTo(5L);
        assertThat(response.getUserName()).isEqualTo("sales01");
        assertThat(response.getFullName()).isEqualTo("Nguyen Van An");
        assertThat(response.getRoles()).containsExactly("SALES");
        assertThat(response.getEmployeeId()).isEqualTo(8L);
        assertThat(session.refreshToken()).isNotEqualTo(OLD_TOKEN);
        assertThat(session.refreshTokenMaxAge()).isEqualTo(Duration.ofDays(5));
        assertThat(storedToken.getRevokedAt()).isEqualTo(NOW);
        assertRefreshTokenSaved(session, staffUser, LocalDateTime.of(2026, 12, 17, 9, 0));
    }

    private void assertRefreshRejected(String refreshToken) {
        LocalDateTime revokedBefore = storedToken.getRevokedAt();

        assertError(() -> service.refresh(refreshToken), ErrorCode.UNAUTHORIZED);

        assertThat(storedToken.getRevokedAt()).isEqualTo(revokedBefore);
        verify(refreshTokenRepository, never()).save(any());
    }

    private void assertRefreshTokenSaved(AuthSession session, User owner, LocalDateTime expiresAt) {
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(session.refreshToken()).hasSize(43);
        assertThat(saved.getValue().getUser()).isSameAs(owner);
        assertThat(saved.getValue().getTokenHash()).isEqualTo(sha256(session.refreshToken()));
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(expiresAt);
    }
}
