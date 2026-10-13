package com.nextroundprep.security.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Generates opaque tokens and the hashes under which they are stored.
 *
 * <p><b>Why SHA-256 and not BCrypt.</b> Password hashing is deliberately slow
 * to survive an offline guessing attack against low-entropy human input. These
 * tokens are 256 bits from a CSPRNG, so there is nothing to guess; the only
 * requirement is that a stolen database row cannot be turned back into a usable
 * token. A fast digest satisfies that, and it keeps refresh — which happens on
 * a timer for every active session — from costing hundreds of milliseconds.
 */
public final class TokenGenerator {

    /** 32 bytes = 256 bits of entropy. */
    private static final int TOKEN_BYTES = 32;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private TokenGenerator() {}

    /** A new URL-safe, unpadded base64 token. Returned to the client exactly once. */
    public static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Hex-encoded SHA-256 of a raw token; this is what the database holds. */
    public static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            // SHA-256 is mandated by the JDK specification; absence is fatal.
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
