package vn.ipoms.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import vn.ipoms.util.DateTimeUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final RestAuthenticationEntryPoint errorWriter;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null && jwtTokenProvider.validateToken(token)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                UserDetails user = userDetailsService.loadUserByUsername(jwtTokenProvider.getUsername(token));
                if (user.isEnabled() && tokenIsCurrent(token, user)) {
                    if (user instanceof UserPrincipal principal && principal.isMustChangePassword()
                            && !isPasswordAction(request)) {
                        errorWriter.write(response, request, vn.ipoms.exception.ErrorCode.PASSWORD_CHANGE_REQUIRED);
                        return;
                    }
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (UsernameNotFoundException e) {
                log.debug("JWT user no longer exists: {}", e.getMessage());
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isPasswordAction(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "POST".equals(request.getMethod()) && ("/api/v1/auth/change-password".equals(path)
                || "/api/v1/auth/logout".equals(path));
    }

    private boolean tokenIsCurrent(String token, UserDetails userDetails) {
        if (!(userDetails instanceof UserPrincipal principal)) {
            return true;
        }
        LocalDateTime global = principal.getAuthValidAfter();
        LocalDateTime station = principal.getStationAuthValidAfter();
        if (global == null && station == null) return true;
        LocalDateTime issuedAt = DateTimeUtils.toLocalDateTime(jwtTokenProvider.getIssuedAt(token).toInstant());
        return (global == null || !issuedAt.isBefore(global))
                && (station == null || !issuedAt.isBefore(station) || !jwtTokenProvider.isStationOrLegacyToken(token));
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        return header != null && header.startsWith(BEARER_PREFIX) ? header.substring(BEARER_PREFIX.length()) : null;
    }
}
