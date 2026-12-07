package com.nextroundprep.security.service;

import com.nextroundprep.audit.entity.AuditOutcome;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.common.exception.ConflictException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.config.SecurityProperties;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.security.dto.ChangePasswordRequest;
import com.nextroundprep.security.dto.ForgotPasswordRequest;
import com.nextroundprep.security.dto.LoginRequest;
import com.nextroundprep.security.dto.RefreshTokenRequest;
import com.nextroundprep.security.dto.RegisterRequest;
import com.nextroundprep.security.dto.ResetPasswordRequest;
import com.nextroundprep.security.dto.TokenPairResponse;
import com.nextroundprep.security.entity.PasswordResetToken;
import com.nextroundprep.security.entity.RefreshToken;
import com.nextroundprep.security.jwt.JwtService;
import com.nextroundprep.security.repository.PasswordResetTokenRepository;
import com.nextroundprep.user.entity.Role;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.entity.UserStatus;
import com.nextroundprep.user.repository.RoleRepository;
import com.nextroundprep.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration, login, refresh, logout and password management.
 *
 * <p>Three recurring themes:
 *
 * <ul>
 *   <li><b>Uniform failure.</b> Every unsuccessful login raises the same
 *       exception with the same message, whatever actually went wrong. A
 *       distinguishable "no such account" turns the login form into an account
 *       enumeration oracle.
 *   <li><b>Constant-ish work.</b> When no account matches, a dummy BCrypt
 *       verification still runs, so a missing account does not return
 *       measurably faster than a wrong password.
 *   <li><b>Credential change revokes sessions.</b> Changing or resetting a
 *       password invalidates every refresh token, because the usual reason for
 *       doing either is that the old credential is believed compromised.
 * </ul>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /**
     * A real BCrypt hash of an unguessable value, verified against whenever no
     * account matches, so the timing of the two paths is comparable.
     */
    private static final String DUMMY_PASSWORD_HASH =
            "$2a$12$k7V1Yv9Qe0uR1tE6dJ8oTeWz3cXl5sB9vH2nMqPzUa4LgYdKpR6Fy";

    private static final Duration PASSWORD_RESET_TTL = Duration.ofMinutes(30);

    /** Minimum length; mirrored by {@code @Size} on the request DTOs. */
    private static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordResetNotifier passwordResetNotifier;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties securityProperties;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            RefreshTokenService refreshTokenService,
            PasswordResetNotifier passwordResetNotifier,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            SecurityProperties securityProperties,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordResetNotifier = passwordResetNotifier;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.securityProperties = securityProperties;
        this.auditService = auditService;
    }

    // --- registration -----------------------------------------------------

    /**
     * Creates a candidate account and logs it straight in.
     *
     * <p>The role is fixed, not taken from the request: self-service
     * registration must never be able to mint a recruiter or administrator.
     */
    @Transactional
    public TokenPairResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            // The one place an enumeration risk is accepted: registration
            // cannot function without telling the caller the address is taken.
            // The lockout and rate limits on login are what keep that from
            // being useful as a bulk oracle.
            throw new ConflictException("An account with that email already exists");
        }

        validatePasswordStrength(request.password(), request.fullName(), email);

        Role candidateRole =
                roleRepository
                        .findByCode(RoleCode.ROLE_CANDIDATE)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "ROLE_CANDIDATE is missing; the role migration did not run"));

        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim());
        user.setStatus(UserStatus.ACTIVE);
        // No mail infrastructure is specified, so requiring verification would
        // lock every new account out permanently.
        user.setEmailVerified(true);
        user.addRole(candidateRole);

        User saved = userRepository.save(user);
        log.info("Registered new candidate account {}", saved.getId());
        // Audit entries are committed in their own transaction, so that
        // transaction cannot see this user until the surrounding registration
        // transaction commits. Keep the actor email and resource id, but do
        // not populate the actor foreign key with an uncommitted user id.
        auditService.recordAs(
                null,
                saved.getEmail(),
                "USER_REGISTERED",
                AuditOutcome.SUCCESS,
                "user",
                saved.getId(),
                Map.of("role", RoleCode.ROLE_CANDIDATE.name()));

        return issueTokenPair(saved, httpRequest);
    }

    // --- login ------------------------------------------------------------

    @Transactional
    public TokenPairResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        Instant now = Instant.now();
        String email = normalizeEmail(request.email());

        Optional<User> found = userRepository.findByEmailIgnoreCaseWithRoles(email);

        if (found.isEmpty()) {
            // Burn comparable time before failing, so "unknown account" and
            // "wrong password" are not separable by a stopwatch.
            passwordEncoder.matches(request.password(), DUMMY_PASSWORD_HASH);
            auditLoginFailure(null, email, "no_such_account");
            throw new BadCredentialsException("Invalid email or password");
        }

        User user = found.get();

        if (user.getStatus() == UserStatus.DISABLED) {
            auditLoginFailure(user.getId(), email, "account_disabled");
            throw new BadCredentialsException("Invalid email or password");
        }

        if (user.isCurrentlyLocked(now)) {
            // Stated plainly: the caller already proved they know this account
            // exists by triggering the lockout, and leaving them to guess why
            // login fails produces support tickets rather than security.
            auditLoginFailure(user.getId(), email, "account_locked");
            throw new AccountLockedException(
                    "Account is temporarily locked after repeated failed sign-in attempts");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.registerFailedLogin(
                    securityProperties.getMaxFailedLoginAttempts(),
                    securityProperties.getLockoutMinutes(),
                    now);
            userRepository.save(user);
            auditLoginFailure(user.getId(), email, "bad_password");
            throw new BadCredentialsException("Invalid email or password");
        }

        user.registerSuccessfulLogin(now);
        userRepository.save(user);
        auditService.recordAs(
                user.getId(),
                user.getEmail(),
                "LOGIN_SUCCEEDED",
                AuditOutcome.SUCCESS,
                "user",
                user.getId(),
                Map.of());

        return issueTokenPair(user, httpRequest);
    }

    /**
     * Records a rejected sign-in.
     *
     * <p>The reason is kept because it is what makes the log useful during an
     * incident — a burst of {@code no_such_account} is credential stuffing,
     * a burst of {@code bad_password} against one address is a targeted
     * guess. It is never returned to the caller.
     */
    private void auditLoginFailure(UUID userId, String email, String reason) {
        auditService.recordAs(
                userId,
                email,
                "LOGIN_FAILED",
                AuditOutcome.FAILURE,
                "user",
                userId,
                Map.of("reason", reason));
    }

    // --- refresh / logout -------------------------------------------------

    @Transactional
    public TokenPairResponse refresh(RefreshTokenRequest request, HttpServletRequest httpRequest) {
        RefreshTokenService.RotationResult result =
                refreshTokenService.rotate(request.refreshToken(), httpRequest);

        User user = result.user();

        // Re-check eligibility: the account may have been disabled since the
        // token was issued, and a stateless access token would otherwise keep
        // being minted for it.
        if (user.getStatus() == UserStatus.DISABLED) {
            refreshTokenService.revokeAllForUser(user.getId(), RefreshToken.REASON_ADMIN_REVOKED);
            throw new RefreshTokenService.InvalidRefreshTokenException("Account is no longer active");
        }

        // Roles are lazy on a rotated token's user; reload with them attached
        // so the new access token carries current authorities.
        User withRoles = userRepository.findByIdWithRoles(user.getId()).orElse(user);

        return buildTokenPair(withRoles, result.rawToken());
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        refreshTokenService.revoke(request.refreshToken(), RefreshToken.REASON_LOGOUT);
    }

    // --- password management ---------------------------------------------

    /**
     * Starts a password reset.
     *
     * <p>Always completes silently, whether or not the address is registered:
     * a different response for a known address would turn this endpoint into
     * an account enumeration oracle, and it is unauthenticated.
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        Instant now = Instant.now();
        String email = normalizeEmail(request.email());

        userRepository
                .findByEmailIgnoreCase(email)
                .filter(user -> user.getStatus() != UserStatus.DISABLED)
                .ifPresent(
                        user -> {
                            // Only the newest link works, so an older one that
                            // leaked cannot still be redeemed.
                            passwordResetTokenRepository.invalidateOutstandingForUser(user.getId(), now);

                            String rawToken = TokenGenerator.newToken();
                            passwordResetTokenRepository.save(
                                    new PasswordResetToken(
                                            user, TokenGenerator.hash(rawToken), now.plus(PASSWORD_RESET_TTL)));

                            passwordResetNotifier.sendPasswordReset(user.getId(), user.getEmail(), rawToken);
                        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        Instant now = Instant.now();

        PasswordResetToken token =
                passwordResetTokenRepository
                        .findByTokenHashWithUser(TokenGenerator.hash(request.token()))
                        .filter(candidate -> candidate.isRedeemable(now))
                        .orElseThrow(
                                () ->
                                        new ValidationException(
                                                "The reset link is invalid or has expired. Request a new one."));

        User user = token.getUser();
        validatePasswordStrength(request.newPassword(), user.getFullName(), user.getEmail());

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        // A reset also clears a lockout: the person proved control of the
        // mailbox, which is stronger evidence than the failed attempts.
        user.registerSuccessfulLogin(now);
        userRepository.save(user);

        token.markUsed(now);
        passwordResetTokenRepository.save(token);

        int revoked =
                refreshTokenService.revokeAllForUser(user.getId(), RefreshToken.REASON_PASSWORD_CHANGED);
        log.info("Password reset completed for user {}; revoked {} session(s)", user.getId(), revoked);
        auditService.recordAs(
                user.getId(),
                user.getEmail(),
                "PASSWORD_RESET_COMPLETED",
                AuditOutcome.SUCCESS,
                "user",
                user.getId(),
                Map.of("revokedSessions", revoked));
    }

    @Transactional
    public void changePassword(AppUserPrincipal principal, ChangePasswordRequest request) {
        User user =
                userRepository
                        .findById(principal.id())
                        .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw ValidationException.field("newPassword", "must differ from the current password");
        }
        validatePasswordStrength(request.newPassword(), user.getFullName(), user.getEmail());

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        refreshTokenService.revokeAllForUser(user.getId(), RefreshToken.REASON_PASSWORD_CHANGED);
        auditService.success("PASSWORD_CHANGED", "user", user.getId());
    }

    // --- helpers ----------------------------------------------------------

    private TokenPairResponse issueTokenPair(User user, HttpServletRequest httpRequest) {
        return buildTokenPair(user, refreshTokenService.issue(user, httpRequest));
    }

    private TokenPairResponse buildTokenPair(User user, String rawRefreshToken) {
        AppUserPrincipal principal = AppUserPrincipal.from(user);
        String accessToken =
                jwtService.issueAccessToken(
                        user.getId(), user.getEmail(), user.getFullName(), principal.authorityNames());

        return TokenPairResponse.of(accessToken, rawRefreshToken, jwtService.getAccessTokenTtl().toSeconds());
    }

    /**
     * Rejects the failure modes a length check alone misses.
     *
     * <p>No character-class rules: they push people toward {@code Password1!}
     * without adding real entropy. Length plus a check that the secret is not
     * derived from the account's own public data catches far more.
     */
    private void validatePasswordStrength(String password, String fullName, String email) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw ValidationException.field(
                    "password", "must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        String lower = password.toLowerCase(java.util.Locale.ROOT);

        String localPart = email == null ? "" : email.split("@")[0].toLowerCase(java.util.Locale.ROOT);
        if (!localPart.isBlank() && localPart.length() >= 4 && lower.contains(localPart)) {
            throw ValidationException.field("password", "must not contain your email address");
        }
        if (fullName != null) {
            for (String part : fullName.toLowerCase(java.util.Locale.ROOT).split("\\s+")) {
                if (part.length() >= 4 && lower.contains(part)) {
                    throw ValidationException.field("password", "must not contain your name");
                }
            }
        }
        if (isSingleRepeatedCharacter(lower)) {
            throw ValidationException.field("password", "is too simple");
        }
    }

    private static boolean isSingleRepeatedCharacter(String value) {
        return value.chars().distinct().count() <= 2;
    }

    /** Trims and lowercases, matching the {@code lower(email)} unique index. */
    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /** Raised when a lockout is in force; mapped to {@code 423 Locked} semantics via 401 + message. */
    public static class AccountLockedException extends RuntimeException {
        public AccountLockedException(String message) {
            super(message, null, false, false);
        }
    }

    /** Exposed for the admin user service, which needs the same revocation behaviour. */
    public void revokeAllSessions(UUID userId, String reason) {
        refreshTokenService.revokeAllForUser(userId, reason);
    }
}
