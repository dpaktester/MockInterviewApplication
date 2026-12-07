package com.nextroundprep.security.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Carries the refresh token for {@code /auth/refresh} and {@code /auth/logout}. */
public record RefreshTokenRequest(@NotBlank @Size(max = 200) String refreshToken) {}
