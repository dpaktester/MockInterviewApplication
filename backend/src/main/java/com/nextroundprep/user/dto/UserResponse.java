package com.nextroundprep.user.dto;

import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A user as returned by the API.
 *
 * <p>There is deliberately no field for the password hash, the failed-attempt
 * counter or the lockout timestamp. Keeping them out of the record means no
 * future edit to a mapper can leak them — the type simply has nowhere to put
 * them.
 */
public record UserResponse(
        UUID id,
        String email,
        String fullName,
        UserStatus status,
        boolean emailVerified,
        List<RoleCode> roles,
        UUID organizationId,
        String organizationName,
        Instant lastLoginAt,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getStatus(),
                user.isEmailVerified(),
                user.getRoles().stream().map(role -> role.getCode()).sorted().toList(),
                user.getOrganization() == null ? null : user.getOrganization().getId(),
                user.getOrganization() == null ? null : user.getOrganization().getName(),
                user.getLastLoginAt(),
                user.getCreatedAt());
    }
}
