package com.nextroundprep.recruiter.service;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.assessment.service.SessionAccessGuard;
import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.recruiter.dto.RecruiterSessionView;
import com.nextroundprep.results.repository.AssessmentResultRepository;
import com.nextroundprep.security.AppUserPrincipal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The recruiter's review queue (spec 12, page 23).
 *
 * <p>The organisation scope is applied in the query, not filtered out of the
 * results afterwards: a recruiter must not be able to learn the size of
 * another organisation's candidate pool from a total count, and paging over a
 * post-filtered list silently returns short pages.
 *
 * <p>A recruiter with no organisation sees nothing. That is intentional — an
 * unassigned recruiter account should be inert rather than global.
 */
@Service
public class RecruiterService {

    private final AssessmentSessionRepository sessions;
    private final AssessmentResultRepository results;
    private final SessionAccessGuard access;

    public RecruiterService(
            AssessmentSessionRepository sessions,
            AssessmentResultRepository results,
            SessionAccessGuard access) {
        this.sessions = sessions;
        this.results = results;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public Page<RecruiterSessionView> sessions(
            UUID candidateId, SessionStatus status, AppUserPrincipal principal, Pageable pageable) {

        UUID organisationId = scopeFor(principal);
        Page<AssessmentSession> page = sessions.search(candidateId, status, organisationId, pageable);
        return page.map(
                session ->
                        RecruiterSessionView.of(
                                session, results.findBySessionId(session.getId()).orElse(null)));
    }

    /**
     * The organisation filter to apply, or {@code null} for an administrator,
     * who is not scoped.
     */
    private UUID scopeFor(AppUserPrincipal principal) {
        if (principal.isAdmin()) {
            return null;
        }
        return access
                .organisationOf(principal)
                .orElseThrow(
                        () ->
                                new ForbiddenException(
                                        "This account is not attached to an organisation, so it has no candidates to review"));
    }
}
