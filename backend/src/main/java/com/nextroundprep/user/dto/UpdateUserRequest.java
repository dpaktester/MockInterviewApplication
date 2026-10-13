package com.nextroundprep.user.dto;

import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.UserStatus;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Administrator-driven account update.
 *
 * <p>Every field is optional; {@code null} means "leave unchanged". The email
 * is not updatable here — changing the address that owns an account is an
 * identity change, not an edit, and belongs in a flow that proves control of
 * the new mailbox.
 */
public record UpdateUserRequest(
        @Size(min = 2, max = 150) String fullName,
        UserStatus status,
        Set<RoleCode> roles,
        UUID organizationId) {}
