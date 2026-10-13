package com.nextroundprep.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Self-service registration payload.
 *
 * <p>No role field: self-registration always produces a candidate. Allowing a
 * client to name its own role would make privilege escalation a single
 * unauthenticated request.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @NotBlank @Size(min = 12, max = 200) String password) {}
