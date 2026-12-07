package com.nextroundprep.candidate.entity;

import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.common.domain.BaseEntity;
import com.nextroundprep.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything a candidate tells us about themselves.
 *
 * <p>Experience is stored as exact years and months (spec section 5) — the
 * candidate is never asked to pick a band. {@link #totalExperienceMonths} is
 * the flattened form used for band resolution and question filtering; it is
 * recomputed on every write rather than being a database generated column so
 * the identical mapping works on the H2-backed fast test suite.
 */
@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "headline", length = 200)
    private String headline;

    @Column(name = "bio", length = 2000)
    private String bio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_job_role_id")
    private JobRole targetJobRole;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears = 0;

    @Column(name = "experience_months", nullable = false)
    private int experienceMonths = 0;

    @Column(name = "total_experience_months", nullable = false)
    private int totalExperienceMonths = 0;

    @Column(name = "target_seniority", length = 120)
    private String targetSeniority;

    @Column(name = "preferred_language", length = 40)
    private String preferredLanguage;

    @Column(name = "target_company", length = 150)
    private String targetCompany;

    @Column(name = "industry", length = 150)
    private String industry;

    @Column(name = "location", length = 150)
    private String location;

    @Column(name = "phone", length = 40)
    private String phone;

    @Column(name = "linkedin_url", length = 300)
    private String linkedinUrl;

    @Column(name = "github_url", length = 300)
    private String githubUrl;

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted = false;

    @OneToMany(
            mappedBy = "profile",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY)
    private List<CandidateSkill> skills = new ArrayList<>();

    protected CandidateProfile() {
        // for JPA
    }

    public CandidateProfile(User user) {
        this.user = user;
    }

    @PrePersist
    @PreUpdate
    void recomputeTotalExperience() {
        this.totalExperienceMonths = experienceYears * 12 + experienceMonths;
    }

    /** Sets both experience components together, keeping the flattened total honest. */
    public void setExperience(int years, int months) {
        this.experienceYears = years;
        this.experienceMonths = months;
        recomputeTotalExperience();
    }

    public void clearSkills() {
        skills.clear();
    }

    public void addSkill(CandidateSkill skill) {
        skills.add(skill);
    }

    public User getUser() {
        return user;
    }

    public String getHeadline() {
        return headline;
    }

    public void setHeadline(String headline) {
        this.headline = headline;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public JobRole getTargetJobRole() {
        return targetJobRole;
    }

    public void setTargetJobRole(JobRole targetJobRole) {
        this.targetJobRole = targetJobRole;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public int getExperienceMonths() {
        return experienceMonths;
    }

    public int getTotalExperienceMonths() {
        return totalExperienceMonths;
    }

    public String getTargetSeniority() {
        return targetSeniority;
    }

    public void setTargetSeniority(String targetSeniority) {
        this.targetSeniority = targetSeniority;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }

    public String getTargetCompany() {
        return targetCompany;
    }

    public void setTargetCompany(String targetCompany) {
        this.targetCompany = targetCompany;
    }

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getLinkedinUrl() {
        return linkedinUrl;
    }

    public void setLinkedinUrl(String linkedinUrl) {
        this.linkedinUrl = linkedinUrl;
    }

    public String getGithubUrl() {
        return githubUrl;
    }

    public void setGithubUrl(String githubUrl) {
        this.githubUrl = githubUrl;
    }

    public boolean isOnboardingCompleted() {
        return onboardingCompleted;
    }

    public void setOnboardingCompleted(boolean onboardingCompleted) {
        this.onboardingCompleted = onboardingCompleted;
    }

    public List<CandidateSkill> getSkills() {
        return skills;
    }
}
