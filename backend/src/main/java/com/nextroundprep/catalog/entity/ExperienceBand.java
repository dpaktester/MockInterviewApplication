package com.nextroundprep.catalog.entity;

import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * A seniority bracket expressed in months of total experience.
 *
 * <p><strong>Boundary rule:</strong> {@code minMonths <= total < maxMonths} —
 * lower bound inclusive, upper bound exclusive, {@code maxMonths == null}
 * meaning open-ended. The specification's ranges ("more than 3 to 6 years")
 * are ambiguous about their endpoints; fixing one convention here means
 * adjacent bands tile the number line exactly once, so no candidate can land
 * in two bands or in none.
 *
 * <p>Bands are rows rather than an enum because the specification calls them
 * configurable, and because organisations disagree about where "senior"
 * starts.
 */
@Entity
@Table(name = "experience_bands")
public class ExperienceBand extends BaseEntity {

    @Column(name = "code", nullable = false, length = 60, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    /** Human-facing title shown on reports — "Senior Engineer". */
    @Column(name = "seniority_label", nullable = false, length = 120)
    private String seniorityLabel;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "min_months", nullable = false)
    private int minMonths;

    @Column(name = "max_months")
    private Integer maxMonths;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected ExperienceBand() {
        // for JPA
    }

    public ExperienceBand(String code, String name, String seniorityLabel, int minMonths, Integer maxMonths) {
        this.code = code;
        this.name = name;
        this.seniorityLabel = seniorityLabel;
        this.minMonths = minMonths;
        this.maxMonths = maxMonths;
    }

    /** True when {@code totalMonths} falls in this band, per the boundary rule above. */
    public boolean covers(int totalMonths) {
        if (totalMonths < minMonths) {
            return false;
        }
        return maxMonths == null || totalMonths < maxMonths;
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

    public String getSeniorityLabel() {
        return seniorityLabel;
    }

    public void setSeniorityLabel(String seniorityLabel) {
        this.seniorityLabel = seniorityLabel;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getMinMonths() {
        return minMonths;
    }

    public void setMinMonths(int minMonths) {
        this.minMonths = minMonths;
    }

    public Integer getMaxMonths() {
        return maxMonths;
    }

    public void setMaxMonths(Integer maxMonths) {
        this.maxMonths = maxMonths;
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
