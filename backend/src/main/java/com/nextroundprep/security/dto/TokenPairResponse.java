package com.nextroundprep.security.dto;

/**
 * The token pair returned by login and refresh.
 *
 * @param accessToken short-lived JWT for the {@code Authorization} header
 * @param refreshToken opaque, single-use token; rotated on every refresh
 * @param tokenType always {@code Bearer}
 * @param expiresInSeconds lifetime of {@code accessToken}, so a client can schedule a refresh
 *     instead of waiting for a 401
 */
public record TokenPairResponse(
        String accessToken, String refreshToken, String tokenType, long expiresInSeconds) {

    public static TokenPairResponse of(String accessToken, String refreshToken, long expiresInSeconds) {
        return new TokenPairResponse(accessToken, refreshToken, "Bearer", expiresInSeconds);
    }
}
