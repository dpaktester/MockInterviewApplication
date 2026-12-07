package com.nextroundprep.security;

import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.user.entity.RoleCode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Reads the current principal out of the security context.
 *
 * <p>A bean rather than a pile of static calls so that services can depend on
 * it explicitly and tests can substitute a stub instead of having to populate a
 * thread-local.
 */
@Component
public class CurrentUserProvider {

    /** The principal, or empty when the request is anonymous. */
    public Optional<AppUserPrincipal> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AppUserPrincipal principal)) {
            return Optional.empty();
        }
        return Optional.of(principal);
    }

    /**
     * The principal, or a failure.
     *
     * <p>Throws {@link ForbiddenException} rather than returning null so a
     * forgotten null check cannot turn into an unauthenticated action that
     * silently proceeds.
     */
    public AppUserPrincipal requireCurrentUser() {
        return currentUser().orElseThrow(() -> new ForbiddenException("Authentication is required"));
    }

    public UUID requireCurrentUserId() {
        return requireCurrentUser().id();
    }

    public boolean hasRole(RoleCode role) {
        return currentUser().map(principal -> principal.hasRole(role)).orElse(false);
    }

    public boolean isAdmin() {
        return hasRole(RoleCode.ROLE_ADMIN);
    }
}
