package vn.ipoms.security;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import vn.ipoms.entity.account.User;
import vn.ipoms.repository.account.UserRepository;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private static final String ACTIVE = "ACTIVE";

    private final UserRepository userRepository;

    /** Called by JwtAuthenticationFilter on every request; the JWT subject is the user name. */
    @Override
    public UserPrincipal loadUserByUsername(String username) {
        return userRepository.findByUserName(username)
                .map(this::toPrincipal)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    /** Roles must be loaded (see UserRepository entity graphs). */
    public UserPrincipal toPrincipal(User user) {
        List<SimpleGrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(SecurityUtils.ROLE_PREFIX + role.getRoleName()))
                .toList();
        return UserPrincipal.builder()
                .id(user.getId())
                .username(user.getUserName())
                .password(user.getHashPassword())
                .dealerId(user.getDealer() != null ? user.getDealer().getId() : null)
                .branchId(user.getBranch() != null ? user.getBranch().getId() : null)
                .enabled(ACTIVE.equals(user.getStatus()) && user.getDeletedDate() == null)
                .authorities(authorities)
                .build();
    }
}
