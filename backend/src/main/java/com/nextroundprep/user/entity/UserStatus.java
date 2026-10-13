package com.nextroundprep.user.entity;

/**
 * Account lifecycle state.
 *
 * <p>Mirrors {@code ck_users_status} in {@code V1__extensions_and_identity.sql}.
 * Persisted by name via {@code @Enumerated(STRING)}, so constants may be added
 * but never renamed or reordered without a migration.
 */
public enum UserStatus {

    /** Normal, may authenticate. */
    ACTIVE,

    /** Deactivated by an administrator. Cannot authenticate; data is retained. */
    DISABLED,

    /**
     * Temporarily locked after too many failed logins.
     *
     * <p>The authoritative check is {@code locked_until > now()}; this status is
     * the human-visible label that accompanies it.
     */
    LOCKED,

    /** Registered but has not yet confirmed the email address. */
    PENDING_VERIFICATION
}
