package vn.ipoms.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.servlet.FilterChain;
import vn.ipoms.exception.ErrorCode;

class JwtAuthenticationFilterTest {
    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/dealers, false",
            "POST, /api/v1/auth/change-password, true",
            "POST, /api/v1/auth/logout, true",
            "GET, /api/v1/auth/change-password, false"
    })
    void temporarySessionOnlyAllowsPasswordChangeOrLogout(String method, String path, boolean allowed)
            throws Exception {
        var tokens = mock(JwtTokenProvider.class);
        var users = mock(CustomUserDetailsService.class);
        var errors = mock(RestAuthenticationEntryPoint.class);
        var chain = mock(FilterChain.class);
        var request = new MockHttpServletRequest(method, path);
        var response = new MockHttpServletResponse();
        request.addHeader("Authorization", "Bearer test-token");
        when(tokens.validateToken("test-token")).thenReturn(true);
        when(tokens.getUsername("test-token")).thenReturn("employee");
        when(users.loadUserByUsername("employee")).thenReturn(UserPrincipal.builder()
                .id(1L).enabled(true).mustChangePassword(true).authorities(List.of()).build());

        try {
            new JwtAuthenticationFilter(tokens, users, errors).doFilter(request, response, chain);
            if (allowed) {
                verify(chain).doFilter(request, response);
                assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
            } else {
                verify(chain, never()).doFilter(any(), any());
                verify(errors).write(eq(response), eq(request), eq(ErrorCode.PASSWORD_CHANGE_REQUIRED));
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
