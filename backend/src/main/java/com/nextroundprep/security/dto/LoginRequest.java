package com.nextroundprep.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credentials presented to {@code POST /api/v1/auth/login}.
 *
 * <p>The password bound here is only length-checked, not policy-checked: a
 * password set before the policy changed must still be able to log in, and
 * rejecting it at the login endpoint would lock the owner out of their own
 * account.
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 200) String password) {}
