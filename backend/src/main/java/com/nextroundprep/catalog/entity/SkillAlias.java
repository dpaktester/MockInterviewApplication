package com.nextroundprep.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * An alternate spelling for a {@link Skill} — "JS" for JavaScript, "postgres"
 * for PostgreSQL.
 *
 * <p>A child table rather than a native array column: it keeps the mapping
 * portable to H2 for the fast test suite, and it lets {@code
 * uq_skill_aliases_alias_lower} enforce that one alias cannot point at two
 * skills, which an array could not express.
 */
@Entity
@Table(name = "skill_aliases")
public class SkillAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "alias", nullable = false, length = 120)
    private String alias;

    protected SkillAlias() {
        // for JPA
    }

    public SkillAlias(Skill skill, String alias) {
        this.skill = skill;
        this.alias = alias;
    }

    public UUID getId() {
        return id;
    }

    public Skill getSkill() {
        return skill;
    }

    public void setSkill(Skill skill) {
        this.skill = skill;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }
}
