package com.nextroundprep.organization.entity;

import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * A tenant: the company whose recruiters run interviews.
 *
 * <p>Users may exist without one — a candidate practising on their own belongs
 * to no organization — so {@code users.organization_id} is nullable and
 * {@code ON DELETE SET NULL}: removing a company must not delete the practice
 * history of the people who interviewed with it.
 */
@Entity
@Table(name = "organizations")
public class Organization extends BaseEntity {

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    /** URL-safe identifier, unique platform-wide. */
    @Column(name = "slug", nullable = false, length = 120, unique = true)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OrganizationStatus status = OrganizationStatus.ACTIVE;

    protected Organization() {
        // for JPA
    }

    public Organization(String name, String slug) {
        this.name = name;
        this.slug = slug;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public OrganizationStatus getStatus() {
        return status;
    }

    public void setStatus(OrganizationStatus status) {
        this.status = status;
    }
}
