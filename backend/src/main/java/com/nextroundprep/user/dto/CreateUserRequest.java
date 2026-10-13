package com.nextroundprep.user.dto;

import com.nextroundprep.user.entity.RoleCode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Administrator-driven account creation.
 *
 * <p>Unlike self-registration this may grant any role, which is why the
 * endpoint is admin-only. No password is accepted: the account is created
 * with an unusable credential and the new user sets their own through the
 * reset flow, so an administrator never knows another person's password.
 */
public record CreateUserRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 150) String fullName,
        @NotEmpty Set<RoleCode> roles,
        UUID organizationId) {}
