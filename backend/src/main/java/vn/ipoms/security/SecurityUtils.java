package vn.ipoms.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class SecurityUtils {

    public static final String ROLE_PREFIX = "ROLE_";

    private SecurityUtils() {
    }

    public static Optional<UserPrincipal> getCurrentUser() {
        return authentication()
                .map(Authentication::getPrincipal)
                .filter(UserPrincipal.class::isInstance)
                .map(UserPrincipal.class::cast);
    }

    public static Optional<Long> getCurrentUserId() {
        Optional<Long> authId = getCurrentUser().map(UserPrincipal::getId);
        if (authId.isPresent()) {
            return authId;
        }
        // Dev / Bypass fallback: check X-User-Id request header or default to 1L
        try {
            org.springframework.web.context.request.RequestAttributes attribs = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes();
            if (attribs instanceof org.springframework.web.context.request.ServletRequestAttributes servletAttribs) {
                String headerVal = servletAttribs.getRequest().getHeader("X-User-Id");
                if (headerVal != null && !headerVal.isBlank()) {
                    return Optional.of(Long.parseLong(headerVal.trim()));
                }
            }
        } catch (Exception ignored) {
        }
        return Optional.of(1L);
    }

    public static Optional<String> getCurrentUsername() {
        return authentication().map(Authentication::getName);
    }

    /** Role names without the ROLE_ prefix, e.g. {"SALES", "MANAGER"}. */
    public static Set<String> getCurrentRoles() {
        return authentication()
                .map(auth -> auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .filter(a -> a.startsWith(ROLE_PREFIX))
                        .map(a -> a.substring(ROLE_PREFIX.length()))
                        .collect(Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
    }

    public static boolean hasRole(String role) {
        return getCurrentRoles().contains(role);
    }

    public static boolean hasAuthority(String authority) {
        return authentication()
                .map(auth -> auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(authority::equals))
                .orElse(false);
    }

    /**
     * Data scope: the dealer id the current user is restricted to, or empty for
     * internal staff who may see all dealers.
     */
    public static Optional<Long> getCurrentDealerScope() {
        return getCurrentUser().map(UserPrincipal::getDealerId);
    }

    /**
     * Data scope of a branch account: the branch id it is restricted to, or empty
     * for
     * head-office accounts and internal staff.
     */
    public static Optional<Long> getCurrentBranchScope() {
        return getCurrentUser().map(UserPrincipal::getBranchId);
    }

    private static Optional<Authentication> authentication() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.of(auth);
    }
}
