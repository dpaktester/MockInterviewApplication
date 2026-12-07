package com.nextroundprep.security.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Prints the reset token to the console so a developer can complete the flow
 * without mail infrastructure.
 *
 * <p>Restricted to the {@code dev} profile, where it is the only
 * implementation present. Under any other profile this bean does not exist,
 * which is the point: a token in the log is an account takeover waiting to
 * happen, and that must be impossible to enable by accident in a deployed
 * environment.
 */
@Component
@Profile("dev")
public class DevPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(DevPasswordResetNotifier.class);

    @Override
    public void sendPasswordReset(UUID userId, String email, String rawToken) {
        log.warn(
                """

                ===========================================================
                 DEV ONLY - password reset token for {}
                 {}
                 This is printed because the 'dev' profile is active.
                ===========================================================
                """,
                email,
                rawToken);
    }
}
