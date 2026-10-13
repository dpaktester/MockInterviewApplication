package com.nextroundprep.catalog.entity;

import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A broad discipline — "Software Engineering", "Data", "Quality Assurance" —
 * under which job roles are grouped.
 *
 * <p>Reference data that administrators maintain at runtime, not an enum: the
 * specification requires new families to be addable without a redeploy.
 */
@Entity
@Table(name = "job_families")
public class JobFamily extends BaseEntity {

    /** Stable machine identifier. Immutable once referenced by imports and seeds. */
    @Column(name = "code", nullable = false, length = 60, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    /**
     * Soft-disable flag. Retiring a family hides it from pickers without
     * breaking the questions and assessments that already point at its roles.
     */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected JobFamily() {
        // for JPA
    }

    public JobFamily(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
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

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
