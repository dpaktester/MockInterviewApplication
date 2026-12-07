package com.nextroundprep.security.service;

import com.nextroundprep.config.JwtProperties;
import com.nextroundprep.security.entity.RefreshToken;
import com.nextroundprep.security.repository.RefreshTokenRepository;
import com.nextroundprep.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns the refresh-token lifecycle: issue, rotate, detect reuse, revoke.
 *
 * <p>The rotation scheme is the standard one for public clients. Each refresh
 * consumes the presented token and issues a successor, linked through {@code
 * replacedBy}. Consumed tokens are retained rather than deleted, which is what
 * makes the key security property possible:
 *
 * <p><b>Reuse detection.</b> A valid-but-already-rotated token can only be
 * presented by someone holding a copy — the legitimate client discarded it the
 * moment it received the successor. That is evidence of theft, and the
 * response is to revoke the whole descendant chain, logging out both the thief
 * and the victim. Refusing only the single request would leave the attacker
 * holding whichever branch of the chain they had already advanced.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    /** Guards against a cycle in {@code replacedBy} corrupting the walk into an infinite loop. */
    private static final int MAX_CHAIN_DEPTH = 256;

    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTtl = Duration.ofDays(jwtProperties.getRefreshTokenTtlDays());
    }

    /**
     * Issues a brand-new refresh token for a fresh login.
     *
     * @return the raw token — the only time it exists outside the client
     */
    @Transactional
    public String issue(User user, HttpServletRequest request) {
        return persist(user, request, null).rawToken();
    }

    /**
     * Validates and rotates a presented refresh token.
     *
     * @return the owning user and the replacement raw token
     * @throws InvalidRefreshTokenException if the token is unknown, expired, or
     *     revoked. The caller must map this to a generic {@code 401}; telling a
     *     client which of the three it was is free reconnaissance.
     */
    @Transactional
    public RotationResult rotate(String rawToken, HttpServletRequest request) {
        Instant now = Instant.now();
        String hash = TokenGenerator.hash(rawToken);

        RefreshToken presented =
                refreshTokenRepository
                        .findByTokenHashWithUser(hash)
                        .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is not recognised"));

        if (presented.isRevoked()) {
            // Theft, or a client that failed to discard the old token. Both are
            // handled the same way, because they are indistinguishable here and
            // the safe interpretation is the hostile one.
            handleReuse(presented, now);
            throw new InvalidRefreshTokenException("Refresh token has been revoked");
        }

        if (presented.isExpired(now)) {
            throw new InvalidRefreshTokenException("Refresh token has expired");
        }

        User owner = presented.getUser();
        IssuedToken replacement = persist(owner, request, presented);

        presented.revoke(RefreshToken.REASON_ROTATED, now);
        presented.setReplacedBy(replacement.entity());
        refreshTokenRepository.save(presented);

        return new RotationResult(owner, replacement.rawToken());
    }

    /** Revokes a single token on logout. Unknown or already-revoked tokens are a no-op. */
    @Transactional
    public void revoke(String rawToken, String reason) {
        refreshTokenRepository
                .findByTokenHashWithUser(TokenGenerator.hash(rawToken))
                .ifPresent(
                        token -> {
                            token.revoke(reason, Instant.now());
                            refreshTokenRepository.save(token);
                        });
    }

    /** Revokes every live session for a user — password change, or administrator action. */
    @Transactional
    public int revokeAllForUser(UUID userId, String reason) {
        return refreshTokenRepository.revokeAllForUser(userId, reason, Instant.now());
    }

    public long countActiveSessions(UUID userId) {
        return refreshTokenRepository.countByUserIdAndRevokedAtIsNull(userId);
    }

    /**
     * Revokes the entire descendant chain of a replayed token.
     *
     * <p>Walks forward through {@code replacedBy} from the replayed node. The
     * successors are exactly the sessions that a thief holding this token could
     * have derived, so they all go. Depth is bounded in case of a cycle.
     */
    private void handleReuse(RefreshToken replayed, Instant now) {
        log.warn(
                "Refresh token reuse detected for user {} - revoking the descendant chain",
                replayed.getUser().getId());

        Set<UUID> visited = new HashSet<>();
        RefreshToken current = replayed;
        int depth = 0;

        while (current != null && depth++ < MAX_CHAIN_DEPTH && visited.add(current.getId())) {
            current.revoke(RefreshToken.REASON_REUSE_DETECTED, now);
            refreshTokenRepository.save(current);
            current = current.getReplacedBy();
        }

        // The chain walk only covers tokens derived from this one. A thief who
        // also logged in independently would keep that session, so every live
        // token for the user is revoked as well.
        refreshTokenRepository.revokeAllForUser(
                replayed.getUser().getId(), RefreshToken.REASON_REUSE_DETECTED, now);
    }

    private IssuedToken persist(User user, HttpServletRequest request, RefreshToken predecessor) {
        String rawToken = TokenGenerator.newToken();
        RefreshToken entity =
                new RefreshToken(
                        user,
                        TokenGenerator.hash(rawToken),
                        Instant.now().plus(refreshTokenTtl),
                        truncate(headerOrNull(request, "User-Agent"), 400),
                        truncate(clientIp(request), 64));

        // Expiry does not slide on rotation: a session has an absolute lifetime
        // measured from the original login, so an attacker who keeps refreshing
        // cannot hold a stolen session open indefinitely.
        if (predecessor != null) {
            entity.setExpiresAt(predecessor.getExpiresAt());
        }

        return new IssuedToken(refreshTokenRepository.save(entity), rawToken);
    }

    private static String headerOrNull(HttpServletRequest request, String name) {
        return request == null ? null : request.getHeader(name);
    }

    /**
     * Best-effort client address.
     *
     * <p>Only the first {@code X-Forwarded-For} hop is taken, and only for
     * display. This value is attacker-controlled when the app is not behind a
     * trusted proxy, so it must never be used for an access decision.
     */
    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr();
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    /** A persisted token together with the raw value the client must be given. */
    private record IssuedToken(RefreshToken entity, String rawToken) {}

    /** The outcome of a successful rotation. */
    public record RotationResult(User user, String rawToken) {}

    /** Signals that a presented refresh token cannot be honoured. */
    public static class InvalidRefreshTokenException extends RuntimeException {
        public InvalidRefreshTokenException(String message) {
            super(message, null, false, false);
        }
    }

    /** Convenience for callers that want an {@link Optional} rather than an exception. */
    public Optional<RefreshToken> findActive(String rawToken) {
        Instant now = Instant.now();
        return refreshTokenRepository
                .findByTokenHashWithUser(TokenGenerator.hash(rawToken))
                .filter(token -> token.isActive(now));
    }
}
