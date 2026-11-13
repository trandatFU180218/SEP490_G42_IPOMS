package vn.ipoms.security;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;

    /** Called by JwtAuthenticationFilter on every request; the JWT subject is the user name. */
    @Override
    public UserPrincipal loadUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(this::toPrincipal)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    /**
     * Roles must be loaded (see UserRepository entity graphs). The data scope comes from the
     * owner of the account: branch.user_id for a BRANCH account, dealer.head_office_user_id for
     * a DEALER account; staff accounts have no dealer scope.
     */
    public UserPrincipal toPrincipal(User user) {
        Set<String> roleCodes = roleCodes(user);
        Long dealerId = null;
        Long branchId = null;
        if (roleCodes.contains(RoleCode.BRANCH.name())) {
            Branch branch = branchRepository.findByUserId(user.getId()).orElse(null);
            if (branch != null) {
                branchId = branch.getId();
                dealerId = branch.getDealer().getId();
            }
        } else if (roleCodes.contains(RoleCode.DEALER.name())) {
            dealerId = dealerRepository.findByHeadOfficeUserId(user.getId()).map(Dealer::getId).orElse(null);
        }

        List<SimpleGrantedAuthority> authorities = roleCodes.stream()
                .map(code -> new SimpleGrantedAuthority(SecurityUtils.ROLE_PREFIX + code))
                .toList();
        return UserPrincipal.builder()
                .id(user.getId())
                .username(user.getUsername())
                .password(user.getPasswordHash())
                .dealerId(dealerId)
                .branchId(branchId)
                .enabled(user.getStatus() == UserAccountStatus.ACTIVE && user.getDeletedAt() == null)
                .authorities(authorities)
                .build();
    }

    /** role.code of every role held by the account, e.g. {"SALES"}. */
    public Set<String> roleCodes(User user) {
        return user.getUserRoles().stream()
                .map(userRole -> userRole.getRole().getCode())
                .collect(Collectors.toUnmodifiableSet());
    }
}
