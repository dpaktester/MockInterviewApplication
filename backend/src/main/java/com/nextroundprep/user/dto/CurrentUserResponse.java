package com.nextroundprep.user.dto;

import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.util.List;
import java.util.UUID;

/**
 * The response for {@code GET /api/v1/users/me}.
 *
 * <p>Carries the derived permission flags alongside the raw roles so the
 * frontend does not have to reimplement the role rules — in particular {@link
 * #canAuthorQuestions()}, where the UI and the service layer disagreeing would
 * show a candidate an authoring form whose submit always fails, or show a
 * recruiter one that it must not.
 */
public record CurrentUserResponse(
        UUID id,
        String email,
        String fullName,
        List<RoleCode> roles,
        UUID organizationId,
        String organizationName,
        boolean canAuthorQuestions,
        boolean canApproveQuestions,
        boolean canManageCatalog,
        boolean canManageUsers,
        boolean canViewAllResults) {

    public static CurrentUserResponse from(User user) {
        List<RoleCode> roles = user.getRoles().stream().map(role -> role.getCode()).sorted().toList();

        boolean admin = roles.contains(RoleCode.ROLE_ADMIN);
        boolean recruiter = roles.contains(RoleCode.ROLE_RECRUITER);

        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                roles,
                user.getOrganization() == null ? null : user.getOrganization().getId(),
                user.getOrganization() == null ? null : user.getOrganization().getName(),
                roles.stream().anyMatch(RoleCode::canAuthorQuestions),
                admin,
                admin,
                admin,
                admin || recruiter);
    }
}
