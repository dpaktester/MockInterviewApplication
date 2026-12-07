package com.nextroundprep.user.entity;

import com.nextroundprep.common.domain.CreationTimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * A grantable role. Reference data: rows are created by migration, never by the
 * application, and {@code ck_roles_code} keeps the table in step with {@link
 * RoleCode}.
 */
@Entity
@Table(name = "roles")
public class Role extends CreationTimestampedEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "code", nullable = false, length = 50, unique = true, updatable = false)
    private RoleCode code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    protected Role() {
        // for JPA
    }

    public Role(RoleCode code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    public RoleCode getCode() {
        return code;
    }

    public void setCode(RoleCode code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
