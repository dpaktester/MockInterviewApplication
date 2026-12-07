package com.nextroundprep.security.jwt;

import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.RoleCode;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Populates the security context from a {@code Bearer} access token.
 *
 * <p>The filter never rejects a request on its own. An absent or unusable token
 * simply leaves the context anonymous, and the authorization rules then decide
 * whether that is acceptable — which keeps public endpoints working and puts
 * every access decision in one place instead of splitting it between a filter
 * and the config.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // An existing authentication means another mechanism already ran;
        // overwriting it here would be a privilege-escalation hazard.
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            extractBearerToken(request)
                    .flatMap(jwtService::parseAccessToken)
                    .flatMap(JwtAuthenticationFilter::toPrincipal)
                    .ifPresent(
                            principal -> {
                                var authentication =
                                        new UsernamePasswordAuthenticationToken(
                                                principal, null, principal.getAuthorities());
                                authentication.setDetails(
                                        new WebAuthenticationDetailsSource().buildDetails(request));
                                SecurityContextHolder.getContext().setAuthentication(authentication);
                            });
        }

        filterChain.doFilter(request, response);
    }

    private static Optional<String> extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? Optional.empty() : Optional.of(token);
    }

    private static Optional<AppUserPrincipal> toPrincipal(Claims claims) {
        Optional<UUID> userId = JwtService.subjectAsUuid(claims);
        if (userId.isEmpty()) {
            return Optional.empty();
        }

        Set<RoleCode> roles = new LinkedHashSet<>();
        Object rawRoles = claims.get(JwtService.CLAIM_ROLES);
        if (rawRoles instanceof List<?> list) {
            for (Object entry : list) {
                // Unknown names are dropped rather than failing the request:
                // a role removed in a later release should degrade the token's
                // authority, not lock the holder out entirely.
                RoleCode.fromCode(String.valueOf(entry)).ifPresent(roles::add);
            }
        }

        return Optional.of(
                AppUserPrincipal.fromClaims(
                        userId.get(),
                        claims.get(JwtService.CLAIM_EMAIL, String.class),
                        claims.get(JwtService.CLAIM_NAME, String.class),
                        Set.copyOf(roles)));
    }
}
