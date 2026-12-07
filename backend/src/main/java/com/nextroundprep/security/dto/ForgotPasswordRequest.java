package com.nextroundprep.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Requests a password-reset link. */
public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 255) String email) {}
