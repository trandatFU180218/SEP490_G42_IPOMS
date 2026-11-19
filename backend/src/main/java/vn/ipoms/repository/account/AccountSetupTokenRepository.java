package vn.ipoms.repository.account;

import java.time.LocalDateTime;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AccountSetupTokenRepository {

    private final JdbcTemplate jdbcTemplate;

    /** Replaces the token while the caller holds the account lock. */
    public void replace(Long userId, byte[] tokenHash, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "DELETE FROM account_setup_token WHERE user_id = ?", userId);
        jdbcTemplate.update("""
                INSERT INTO account_setup_token (user_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                """, userId, tokenHash, expiresAt);
    }

    public Optional<Long> findValidUserId(byte[] tokenHash, LocalDateTime now) {
        return jdbcTemplate.query("""
                SELECT user_id
                FROM account_setup_token
                WHERE token_hash = ? AND expires_at > ?
                """, (result, rowNumber) -> result.getLong("user_id"), tokenHash, now)
                .stream()
                .findFirst();
    }

    public boolean consume(Long userId, byte[] tokenHash, LocalDateTime now) {
        return jdbcTemplate.update("""
                DELETE FROM account_setup_token
                WHERE user_id = ? AND token_hash = ? AND expires_at > ?
                """, userId, tokenHash, now) == 1;
    }
}
