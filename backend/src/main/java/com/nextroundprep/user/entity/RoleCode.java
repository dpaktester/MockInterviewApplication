package com.nextroundprep.user.entity;

import java.util.Arrays;
import java.util.Optional;

/**
 * The four roles the platform recognises.
 *
 * <p>The {@code ROLE_} prefix is part of the stored code because Spring
 * Security's {@code hasRole()} adds it implicitly; keeping it in the database
 * means the authority string and the row are literally the same value and
 * cannot drift.
 *
 * <p><b>Authoring rule (specification).</b> Candidates and administrators may
 * author questions — candidate submissions are forced into review — while the
 * recruiter/interviewer role may not author or import at all. {@link
 * #canAuthorQuestions()} is the single place that encodes this, so the service
 * layer and the UI cannot disagree about it.
 */
public enum RoleCode {

    /** Takes assessments, manages their own profile, may propose questions for review. */
    ROLE_CANDIDATE,

    /**
     * Interviewer. Schedules assessments, reviews results and leaves feedback.
     *
     * <p>Explicitly <em>not</em> permitted to author or import questions: an
     * interviewer who writes the questions they will later grade can steer the
     * bank toward their own candidates.
     */
    ROLE_RECRUITER,

    /** Full platform administration, including question approval and the catalog. */
    ROLE_ADMIN,

    /** Manages a single organization's members and templates, but not the platform. */
    ROLE_ORG_MANAGER;

    /** The authority string without the {@code ROLE_} prefix, for {@code hasRole()}. */
    public String shortName() {
        return name().substring("ROLE_".length());
    }

    /**
     * Whether this role may create or import questions.
     *
     * @return {@code true} for candidates and administrators; {@code false} for
     *     recruiters and organization managers
     */
    public boolean canAuthorQuestions() {
        return this == ROLE_CANDIDATE || this == ROLE_ADMIN;
    }

    /**
     * Whether questions authored by this role are publishable immediately.
     *
     * <p>Only administrators may publish directly; anything a candidate writes
     * enters the approval queue.
     */
    public boolean canPublishQuestionsDirectly() {
        return this == ROLE_ADMIN;
    }

    public static Optional<RoleCode> fromCode(String code) {
        return Arrays.stream(values()).filter(role -> role.name().equals(code)).findFirst();
    }
}
