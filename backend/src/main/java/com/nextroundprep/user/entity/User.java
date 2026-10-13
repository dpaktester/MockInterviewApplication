package com.nextroundprep.user.entity;

import com.nextroundprep.common.domain.BaseEntity;
import com.nextroundprep.organization.entity.Organization;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A platform account.
 *
 * <p>Note what is absent: no profile fields, no résumé, no assessment history.
 * A user is only an identity plus the state needed to authenticate it. Everything
 * candidate-specific lives in {@code CandidateProfile}, so a recruiter or
 * administrator account does not carry a hollow set of candidate columns.
 */
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    /**
     * Stored as entered so it can be displayed back correctly. Uniqueness and
     * lookup are case-insensitive via the {@code uq_users_email_lower}
     * functional index — two accounts differing only in case would otherwise be
     * an account-takeover vector.
     */
    @Column(name = "email", nullable = false, length = 255)
    private String email;

    /** BCrypt hash. Never logged, never serialised: no getter is exposed to any DTO mapper. */
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    /**
     * Eagerly fetched, uniquely among this entity's associations: every
     * authenticated request needs the authorities, so making it lazy would just
     * guarantee a second query plus a detached-proxy hazard in the JWT filter.
     * The set is tiny and bounded by the number of roles.
     */
    @ManyToMany(fetch = FetchType.EAGER, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new LinkedHashSet<>();

    protected User() {
        // for JPA
    }

    public User(String email, String passwordHash, String fullName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
    }

    // --- authentication state -------------------------------------------

    /**
     * Whether a lockout is currently in force.
     *
     * <p>Driven by the timestamp rather than by {@link UserStatus#LOCKED} so a
     * lock expires on its own without a scheduled job having to sweep rows.
     */
    public boolean isCurrentlyLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** True when the account may authenticate at all, ignoring the password. */
    public boolean isEligibleForLogin(Instant now) {
        return (status == UserStatus.ACTIVE || status == UserStatus.LOCKED) && !isCurrentlyLocked(now);
    }

    /** Records a failed attempt and applies a lockout once the threshold is reached. */
    public void registerFailedLogin(int maxAttempts, int lockoutMinutes, Instant now) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= maxAttempts) {
            lockedUntil = now.plusSeconds(60L * lockoutMinutes);
            status = UserStatus.LOCKED;
            // The counter resets with the lock, so the next lockout needs another
            // full run of failures rather than a single attempt.
            failedLoginAttempts = 0;
        }
    }

    /** Clears failure state after a successful authentication. */
    public void registerSuccessfulLogin(Instant now) {
        failedLoginAttempts = 0;
        lockedUntil = null;
        lastLoginAt = now;
        if (status == UserStatus.LOCKED) {
            status = UserStatus.ACTIVE;
        }
    }

    // --- roles ------------------------------------------------------------

    public void addRole(Role role) {
        roles.add(role);
    }

    public void removeRole(Role role) {
        roles.remove(role);
    }

    public boolean hasRole(RoleCode code) {
        return roles.stream().anyMatch(role -> role.getCode() == code);
    }

    /** True if any held role may author questions; see {@link RoleCode#canAuthorQuestions()}. */
    public boolean canAuthorQuestions() {
        return roles.stream().anyMatch(role -> role.getCode().canAuthorQuestions());
    }

    // --- accessors --------------------------------------------------------

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public UserStatus getStatus() {
        return status;
    }

    public void setStatus(UserStatus status) {
        this.status = status;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public void setFailedLoginAttempts(int failedLoginAttempts) {
        this.failedLoginAttempts = failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public void setLockedUntil(Instant lockedUntil) {
        this.lockedUntil = lockedUntil;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public Organization getOrganization() {
        return organization;
    }

    public void setOrganization(Organization organization) {
        this.organization = organization;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public void setRoles(Set<Role> roles) {
        this.roles = roles;
    }
}
