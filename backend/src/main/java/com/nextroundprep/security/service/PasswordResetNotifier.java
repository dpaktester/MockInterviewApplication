package com.nextroundprep.security.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Delivers a password-reset token to its owner.
 *
 * <p>An interface with a logging implementation rather than an SMTP client:
 * the specification defines no mail infrastructure, and inventing one would
 * add a hard runtime dependency that cannot be tested here. The seam is what
 * matters — a deployment that has mail can supply its own bean without any
 * change to the reset flow.
 */
public interface PasswordResetNotifier {

    /**
     * @param rawToken the single-use token; must never be persisted or logged
     *     anywhere an operator-readable copy would outlive its expiry
     */
    void sendPasswordReset(UUID userId, String email, String rawToken);

    /**
     * Default implementation: records that a reset was requested, without the
     * token itself.
     *
     * <p>Logging the token would make every operator with log access able to
     * take over any account, so the value is emitted only under the {@code dev}
     * profile by {@code DevPasswordResetNotifier} — which is why this bean is
     * excluded there rather than merely out-ranked. Two competing primaries
     * would fail to start.
     */
    @Component
    @Profile("!dev")
    class LoggingPasswordResetNotifier implements PasswordResetNotifier {

        private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetNotifier.class);

        @Override
        public void sendPasswordReset(UUID userId, String email, String rawToken) {
            log.info(
                    "Password reset requested for user {} - no notifier is configured, "
                            + "so the token was not delivered",
                    userId);
        }
    }
}
