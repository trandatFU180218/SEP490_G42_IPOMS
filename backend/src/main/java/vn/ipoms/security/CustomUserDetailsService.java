package vn.ipoms.security;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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

        Set<SimpleGrantedAuthority> authorities = new LinkedHashSet<>();
        roleCodes.stream()
                .map(code -> new SimpleGrantedAuthority(SecurityUtils.ROLE_PREFIX + code))
                .forEach(authorities::add);
        user.getUserRoles().stream()
                .filter(userRole -> userRole.getRole().isActive()
                        && userRole.getRole().getDeletedAt() == null)
                .flatMap(userRole -> userRole.getRole().getPermissions().stream())
                .map(permission -> new SimpleGrantedAuthority(permission.getCode()))
                .forEach(authorities::add);
        return UserPrincipal.builder()
                .id(user.getId())
                .username(user.getUsername())
                .password(user.getPasswordHash())
                .dealerId(dealerId)
                .branchId(branchId)
                .enabled(user.getStatus() == UserAccountStatus.ACTIVE && user.getDeletedAt() == null)
                .authValidAfter(user.getAuthValidAfter())
                .stationAuthValidAfter(user.getStationAuthValidAfter())
                .mustChangePassword(user.isMustChangePassword())
                .authorities(List.copyOf(authorities))
                .build();
    }

    /**
     * Effective role codes. A custom role contributes both its own code and its seeded base
     * code so existing data-scope rules (for example SALES) continue to apply.
     */
    public Set<String> roleCodes(User user) {
        return user.getUserRoles().stream()
                .filter(userRole -> userRole.getRole().isActive()
                        && userRole.getRole().getDeletedAt() == null)
                .flatMap(userRole -> userRole.getRole().getBaseRole() == null
                        ? Stream.of(userRole.getRole().getCode())
                        : Stream.of(userRole.getRole().getCode(),
                        userRole.getRole().getBaseRole().getCode()))
                .collect(Collectors.toUnmodifiableSet());
    }
}
