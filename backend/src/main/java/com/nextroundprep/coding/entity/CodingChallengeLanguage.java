package com.nextroundprep.coding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * A language offered for one challenge, with its starter code.
 *
 * <p>Drives the IDE language dropdown. The dropdown shows the intersection of
 * these rows and the runner allowlist, so disabling a runtime in configuration
 * immediately removes it from the UI.
 */
@Entity
@Table(name = "coding_challenge_languages")
public class CodingChallengeLanguage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coding_challenge_id", nullable = false)
    private CodingChallenge challenge;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 30)
    private CodeLanguage language;

    @Column(name = "starter_code", columnDefinition = "TEXT")
    private String starterCode;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    protected CodingChallengeLanguage() {
        // for JPA
    }

    public CodingChallengeLanguage(
            CodingChallenge challenge, CodeLanguage language, String starterCode) {
        this.challenge = challenge;
        this.language = language;
        this.starterCode = starterCode;
    }

    public UUID getId() {
        return id;
    }

    public CodingChallenge getChallenge() {
        return challenge;
    }

    public CodeLanguage getLanguage() {
        return language;
    }

    public String getStarterCode() {
        return starterCode;
    }

    public void setStarterCode(String starterCode) {
        this.starterCode = starterCode;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }
}
