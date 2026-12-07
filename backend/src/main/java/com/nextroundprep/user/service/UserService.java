package com.nextroundprep.user.service;

import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.exception.ConflictException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.organization.repository.OrganizationRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.security.entity.RefreshToken;
import com.nextroundprep.security.service.AuthService;
import com.nextroundprep.security.service.TokenGenerator;
import com.nextroundprep.user.dto.CreateUserRequest;
import com.nextroundprep.user.dto.CurrentUserResponse;
import com.nextroundprep.user.dto.UpdateProfileRequest;
import com.nextroundprep.user.dto.UpdateUserRequest;
import com.nextroundprep.user.dto.UserResponse;
import com.nextroundprep.user.entity.Role;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import com.nextroundprep.user.repository.RoleRepository;
import com.nextroundprep.user.repository.UserRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Account administration and self-service profile reads. */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            OrganizationRepository organizationRepository,
            PasswordEncoder passwordEncoder,
            AuthService authService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.auditService = auditService;
    }

    // --- self service -----------------------------------------------------

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(AppUserPrincipal principal) {
        return CurrentUserResponse.from(loadWithRoles(principal.id()));
    }

    @Transactional
    public CurrentUserResponse updateOwnProfile(AppUserPrincipal principal, UpdateProfileRequest request) {
        User user = loadWithRoles(principal.id());
        if (request.fullName() != null) {
            user.setFullName(request.fullName().trim());
        }
        return CurrentUserResponse.from(userRepository.save(user));
    }

    // --- administration ---------------------------------------------------

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(
            String search, UserStatus status, RoleCode role, Pageable pageable) {
        String term = search == null || search.isBlank() ? null : search.trim();
        return PageResponse.from(
                userRepository.search(term, status, role, pageable), UserResponse::from);
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return UserResponse.from(loadWithRoles(id));
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with that email already exists");
        }

        User user = new User(email, unusablePasswordHash(), request.fullName().trim());
        // Created active, but with no usable credential: the account can only
        // be entered through the password-reset flow, so an administrator never
        // handles another person's password.
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        applyRoles(user, request.roles());
        user.setOrganization(resolveOrganization(request.organizationId()));

        User saved = userRepository.save(user);
        log.info("Administrator created account {} with roles {}", saved.getId(), request.roles());
        auditService.success(
                "USER_CREATED",
                "user",
                saved.getId(),
                Map.of("email", saved.getEmail(), "roles", request.roles().toString()));
        return UserResponse.from(saved);
    }

    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request, AppUserPrincipal actor) {
        User user = loadWithRoles(id);
        Set<RoleCode> rolesBefore =
                user.getRoles().stream()
                        .map(Role::getCode)
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        UserStatus statusBefore = user.getStatus();

        if (request.fullName() != null) {
            user.setFullName(request.fullName().trim());
        }

        if (request.roles() != null && !request.roles().isEmpty()) {
            guardAgainstSelfDemotion(user, actor, request.roles());
            guardAgainstLastAdminRemoval(user, request.roles());
            applyRoles(user, request.roles());
        }

        if (request.organizationId() != null) {
            user.setOrganization(resolveOrganization(request.organizationId()));
        }

        if (request.status() != null && request.status() != user.getStatus()) {
            applyStatusChange(user, request.status(), actor);
        }

        User saved = userRepository.save(user);
        Set<RoleCode> rolesAfter =
                saved.getRoles().stream()
                        .map(Role::getCode)
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));

        // Role and status changes are the two edits worth reconstructing later,
        // so both sides of the change are recorded rather than just the new value.
        if (!rolesBefore.equals(rolesAfter)) {
            auditService.success(
                    "USER_ROLES_CHANGED",
                    "user",
                    saved.getId(),
                    Map.of("previousRoles", rolesBefore.toString(), "newRoles", rolesAfter.toString()));
        }
        if (statusBefore != saved.getStatus()) {
            auditService.success(
                    "USER_STATUS_CHANGED",
                    "user",
                    saved.getId(),
                    Map.of("previousStatus", statusBefore.name(), "newStatus", saved.getStatus().name()));
        }

        return UserResponse.from(saved);
    }

    /**
     * Disables an account.
     *
     * <p>Rows are never deleted: assessments, question authorship and audit
     * entries all reference the user, and removing the row would either cascade
     * that history away or leave dangling references in an audit trail that is
     * supposed to be immutable.
     */
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    @Transactional
    public UserResponse disable(UUID id, AppUserPrincipal actor) {
        User user = loadWithRoles(id);
        applyStatusChange(user, UserStatus.DISABLED, actor);
        auditService.success("USER_DISABLED", "user", user.getId(), Map.of("email", user.getEmail()));
        return UserResponse.from(userRepository.save(user));
    }

    // --- helpers ----------------------------------------------------------

    private void applyStatusChange(User user, UserStatus newStatus, AppUserPrincipal actor) {
        if (newStatus == UserStatus.DISABLED) {
            if (user.getId().equals(actor.id())) {
                throw new ValidationException("You cannot disable your own account");
            }
            if (user.hasRole(RoleCode.ROLE_ADMIN) && isLastActiveAdmin(user)) {
                throw new ConflictException("The last active administrator cannot be disabled");
            }
            // A disabled account must stop working now, not when its access
            // token happens to expire. Refresh tokens are revoked so no new
            // access token can be minted.
            authService.revokeAllSessions(user.getId(), RefreshToken.REASON_ADMIN_REVOKED);
        }

        if (newStatus == UserStatus.ACTIVE) {
            // Reactivating also clears any lockout, which would otherwise keep
            // the account unusable for no reason.
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }

        user.setStatus(newStatus);
    }

    private void guardAgainstSelfDemotion(User user, AppUserPrincipal actor, Set<RoleCode> newRoles) {
        if (user.getId().equals(actor.id()) && !newRoles.contains(RoleCode.ROLE_ADMIN)) {
            // Without this, an administrator can lock themselves — and possibly
            // everyone — out of the admin surface with one request.
            throw new ValidationException("You cannot remove your own administrator role");
        }
    }

    private void guardAgainstLastAdminRemoval(User user, Set<RoleCode> newRoles) {
        boolean losingAdmin = user.hasRole(RoleCode.ROLE_ADMIN) && !newRoles.contains(RoleCode.ROLE_ADMIN);
        if (losingAdmin && isLastActiveAdmin(user)) {
            throw new ConflictException("The last administrator role cannot be removed");
        }
    }

    private boolean isLastActiveAdmin(User user) {
        return userRepository.countByRole(RoleCode.ROLE_ADMIN) <= 1 && user.hasRole(RoleCode.ROLE_ADMIN);
    }

    private void applyRoles(User user, Set<RoleCode> codes) {
        List<Role> resolved = roleRepository.findByCodeIn(codes);
        if (resolved.size() != codes.size()) {
            throw new UnknownReferenceException("One or more roles do not exist");
        }
        user.setRoles(new LinkedHashSet<>(resolved));
    }

    private Organization resolveOrganization(UUID organizationId) {
        if (organizationId == null) {
            return null;
        }
        return organizationRepository
                .findById(organizationId)
                .orElseThrow(() -> new UnknownReferenceException("Organization does not exist"));
    }

    private User loadWithRoles(UUID id) {
        return userRepository.findByIdWithRoles(id).orElseThrow(() -> NotFoundException.of("User"));
    }

    /**
     * A BCrypt hash of a random value that is immediately discarded.
     *
     * <p>Deliberately a well-formed hash rather than a sentinel like {@code
     * "!"}: the encoder must do real work and fail honestly, instead of
     * throwing on a malformed hash and producing a different error — and a
     * different response time — for accounts in this state.
     */
    private String unusablePasswordHash() {
        return passwordEncoder.encode(TokenGenerator.newToken());
    }
}
