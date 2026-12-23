package vn.ipoms.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** The current user is the signed-in account only: no header and no default account stands in for it. */
class SecurityUtilsCurrentUserTest {

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void nobodySignedInMeansNoCurrentUser() {
        assertThat(SecurityUtils.getCurrentUserId()).isEmpty();
    }

    @Test
    void anXUserIdHeaderDoesNotSignAnybodyIn() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-User-Id", "42");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(SecurityUtils.getCurrentUserId()).isEmpty();
    }

    @Test
    void theSignedInAccountIsTheCurrentUser() {
        UserPrincipal principal = UserPrincipal.builder().id(42L).username("worker-42").authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        assertThat(SecurityUtils.getCurrentUserId()).contains(42L);
    }
}
