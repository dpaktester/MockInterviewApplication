package com.nextroundprep.security.jwt;

import com.nextroundprep.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Issues and verifies stateless access tokens (HS256).
 *
 * <p><b>Only access tokens are JWTs.</b> Refresh tokens are opaque random
 * strings held in the database, because a refresh token must be revocable the
 * instant it is rotated or a password changes — and a self-contained JWT, by
 * construction, cannot be withdrawn before it expires. Access tokens accept
 * that trade-off in exchange for stateless verification, which is why their
 * lifetime is kept to minutes.
 *
 * <p>The token carries the user id as subject plus display-only claims (email,
 * name, roles). Authorities come from the token rather than from a per-request
 * database read; the short lifetime bounds how long a revoked role stays
 * effective.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    /** Claim holding the granted authority strings. */
    public static final String CLAIM_ROLES = "roles";

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_NAME = "name";

    /**
     * Distinguishes an access token from any other HS256 token signed with the
     * same key. Without it, a token minted for another purpose could be
     * presented as a bearer credential.
     */
    public static final String CLAIM_TOKEN_TYPE = "typ";

    public static final String TOKEN_TYPE_ACCESS = "access";

    private final SecretKey signingKey;
    private final String issuer;
    private final Duration accessTokenTtl;

    public JwtService(JwtProperties properties) {
        // Keys.hmacShaKeyFor rejects anything under 256 bits, which is the
        // last line of defence behind ProductionConfigGuard.
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.issuer = properties.getIssuer();
        this.accessTokenTtl = Duration.ofMinutes(properties.getAccessTokenTtlMinutes());
    }

    /** Lifetime of a freshly issued access token, reported to clients as {@code expiresInSeconds}. */
    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public String issueAccessToken(UUID userId, String email, String fullName, List<String> authorities) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(userId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenTtl)))
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS)
                .claim(CLAIM_EMAIL, email)
                .claim(CLAIM_NAME, fullName)
                .claim(CLAIM_ROLES, authorities)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Verifies signature, issuer, expiry and token type.
     *
     * @return the parsed claims, or empty if the token is unusable for any
     *     reason. Callers get no detail about <em>why</em>; the distinction
     *     between "expired", "bad signature" and "wrong issuer" is useful to an
     *     attacker and useless to a legitimate client, which simply refreshes.
     */
    public Optional<Claims> parseAccessToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims =
                    Jwts.parser()
                            .verifyWith(signingKey)
                            .requireIssuer(issuer)
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();

            if (!TOKEN_TYPE_ACCESS.equals(claims.get(CLAIM_TOKEN_TYPE, String.class))) {
                log.debug("Rejected token with unexpected type claim");
                return Optional.empty();
            }
            return Optional.of(claims);
        } catch (ExpiredJwtException ex) {
            log.debug("Rejected expired access token");
            return Optional.empty();
        } catch (JwtException | IllegalArgumentException ex) {
            // Covers bad signatures, malformed input and unsupported algorithms.
            log.debug("Rejected invalid access token: {}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Extracts the subject as a UUID, tolerating a token whose subject is not one. */
    public static Optional<UUID> subjectAsUuid(Claims claims) {
        try {
            return Optional.of(UUID.fromString(claims.getSubject()));
        } catch (IllegalArgumentException | NullPointerException ex) {
            return Optional.empty();
        }
    }
}
