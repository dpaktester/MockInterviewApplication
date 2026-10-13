package com.nextroundprep.catalog.entity;

import com.nextroundprep.common.domain.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/**
 * A competency the platform can test — "Java", "SQL", "System Design".
 *
 * <p>The organising key of the whole question bank: questions, role
 * requirements and coverage reporting all hang off a skill.
 */
@Entity
@Table(name = "skills")
public class Skill extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_category_id", nullable = false)
    private SkillCategory category;

    @Column(name = "code", nullable = false, length = 80, unique = true)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    /**
     * How many questions this skill is meant to hold.
     *
     * <p>Per-skill rather than one global constant, because "SQL" and
     * "Kubernetes" do not need the same depth. Drives the coverage report,
     * which is how an administrator finds the thin areas.
     */
    @Column(name = "target_question_count", nullable = false)
    private int targetQuestionCount = 1000;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /**
     * Alternate spellings used when matching a résumé or job description.
     *
     * <p>Cascaded and orphan-removing because an alias has no meaning apart
     * from its skill — it is a value, not an independently managed row.
     */
    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<SkillAlias> aliases = new ArrayList<>();

    protected Skill() {
        // for JPA
    }

    public Skill(SkillCategory category, String code, String name) {
        this.category = category;
        this.code = code;
        this.name = name;
    }

    /** Adds an alias, keeping both sides of the association consistent. */
    public void addAlias(String alias) {
        aliases.add(new SkillAlias(this, alias));
    }

    public void clearAliases() {
        aliases.clear();
    }

    public SkillCategory getCategory() {
        return category;
    }

    public void setCategory(SkillCategory category) {
        this.category = category;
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

    public int getTargetQuestionCount() {
        return targetQuestionCount;
    }

    public void setTargetQuestionCount(int targetQuestionCount) {
        this.targetQuestionCount = targetQuestionCount;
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

    public List<SkillAlias> getAliases() {
        return aliases;
    }

    public void setAliases(List<SkillAlias> aliases) {
        this.aliases = aliases;
    }
}
