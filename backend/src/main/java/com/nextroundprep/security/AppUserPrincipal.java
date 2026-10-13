package com.nextroundprep.security;

import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The authenticated principal placed in the security context.
 *
 * <p>Deliberately a detached value object rather than the {@link User} entity.
 * Putting a managed entity in the security context would keep it reachable
 * after its persistence context closed, invite lazy-initialisation failures in
 * unrelated code, and carry the password hash into every request scope. This
 * holds only what authorization needs.
 */
public record AppUserPrincipal(
        UUID id, String email, String fullName, Set<RoleCode> roles, Collection<GrantedAuthority> authorities)
        implements UserDetails {

    public static AppUserPrincipal from(User user) {
        Set<RoleCode> roleCodes =
                user.getRoles().stream().map(role -> role.getCode()).collect(Collectors.toUnmodifiableSet());
        return new AppUserPrincipal(
                user.getId(), user.getEmail(), user.getFullName(), roleCodes, toAuthorities(roleCodes));
    }

    /** Rebuilds a principal from verified JWT claims, without touching the database. */
    public static AppUserPrincipal fromClaims(
            UUID id, String email, String fullName, Set<RoleCode> roles) {
        return new AppUserPrincipal(id, email, fullName, roles, toAuthorities(roles));
    }

    private static Collection<GrantedAuthority> toAuthorities(Set<RoleCode> roles) {
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role.name()))
                .toList();
    }

    public boolean hasRole(RoleCode role) {
        return roles.contains(role);
    }

    public boolean isAdmin() {
        return roles.contains(RoleCode.ROLE_ADMIN);
    }

    /** See {@link RoleCode#canAuthorQuestions()} — true for candidates and admins only. */
    public boolean canAuthorQuestions() {
        return roles.stream().anyMatch(RoleCode::canAuthorQuestions);
    }

    public List<String> authorityNames() {
        return roles.stream().map(RoleCode::name).sorted().toList();
    }

    // --- UserDetails ------------------------------------------------------

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    /**
     * Always {@code null}: this principal is built after authentication has
     * already succeeded, so no credential is retained in memory.
     */
    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * Always {@code true}. Lockout is enforced at login against the database;
     * an access token already issued is valid for its few remaining minutes.
     */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
