package vn.ipoms.service.account.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.AccountSetupTokenRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.service.account.AccountSetupService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
public class AccountSetupServiceImpl implements AccountSetupService {

    private static final SecureRandom TOKEN_RANDOM = new SecureRandom();

    private final AccountSetupTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.account-setup.token-ttl-minutes:30}")
    private int tokenTtlMinutes;

    @Override
    @Transactional
    public String issueSetupToken(Long userId) {
        User user = lockAccountAwaitingSetup(userId);
        if (tokenTtlMinutes <= 0) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }

        byte[] randomBytes = new byte[32];
        TOKEN_RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        tokenRepository.replace(
                user.getId(), hashToken(token), DateTimeUtils.now().plusMinutes(tokenTtlMinutes));
        return token;
    }

    @Override
    @Transactional
    public void setInitialPassword(String token, String newPassword) {
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        byte[] tokenHash = hashToken(token);
        Long userId = tokenRepository.findValidUserId(tokenHash, DateTimeUtils.now())
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN));
        User user = lockAccountAwaitingSetup(userId);

        LocalDateTime now = DateTimeUtils.now();
        if (!tokenRepository.consume(user.getId(), tokenHash, now)) {
            throw new AppException(ErrorCode.INVALID_TOKEN);
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
    }

    private User lockAccountAwaitingSetup(Long userId) {
        return userRepository.findByIdForUpdate(userId)
                .filter(user -> user.getStatus() == UserAccountStatus.ACTIVE)
                .filter(user -> user.getDeletedAt() == null && user.isMustChangePassword())
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_TOKEN));
    }

    private byte[] hashToken(String token) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new AppException(ErrorCode.INTERNAL_ERROR, exception);
        }
    }
}
