package vn.ipoms.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    // TODO: inject AccountRepository once the account/role tables are modeled, then map
    //  Account -> UserPrincipal (id, username, passwordHash, dealerId, branchId, enabled, ROLE_xxx authorities).

    @Override
    public UserPrincipal loadUserByUsername(String username) {
        throw new UsernameNotFoundException("User not found: " + username);
    }
}
