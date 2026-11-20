package vn.ipoms.security;

import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.time.LocalDateTime;

/**
 * Authenticated user stored in the SecurityContext. dealerId is set only for dealer
 * accounts and drives the data-scope filter (a dealer sees only its own data).
 * branchId is set only for branch accounts: a branch sees only its own branch, while a
 * head-office account (dealerId set, branchId null) sees every branch of its dealer.
 */
@Getter
@Builder
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final Long dealerId;
    private final Long branchId;
    private final boolean enabled;
    private final boolean mustChangePassword;
    private final LocalDateTime authValidAfter;
    private final LocalDateTime stationAuthValidAfter;
    private final Collection<? extends GrantedAuthority> authorities;

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return enabled;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
}
