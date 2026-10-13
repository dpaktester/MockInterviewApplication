package com.nextroundprep.organization.entity;

import com.nextroundprep.common.domain.CreationTimestampedEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Membership of a user in an organization.
 *
 * <p>Separate from the platform-wide {@code user_roles} because the two answer
 * different questions: {@link com.nextroundprep.user.entity.RoleCode} decides
 * what someone may <em>do</em>, this decides which tenant's data they may do it
 * <em>to</em>.
 */
@Entity
@Table(name = "organization_members")
public class OrganizationMember extends CreationTimestampedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_in_org", nullable = false, length = 50)
    private OrganizationRole roleInOrg = OrganizationRole.MEMBER;

    protected OrganizationMember() {
        // for JPA
    }

    public OrganizationMember(Organization organization, User user, OrganizationRole roleInOrg) {
        this.organization = organization;
        this.user = user;
        this.roleInOrg = roleInOrg;
    }

    public Organization getOrganization() {
        return organization;
    }

    public void setOrganization(Organization organization) {
        this.organization = organization;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public OrganizationRole getRoleInOrg() {
        return roleInOrg;
    }

    public void setRoleInOrg(OrganizationRole roleInOrg) {
        this.roleInOrg = roleInOrg;
    }
}
