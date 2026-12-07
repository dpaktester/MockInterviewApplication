package com.nextroundprep.recruiter.service;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.assessment.service.SessionAccessGuard;
import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.recruiter.dto.RecruiterAnswerView;
import com.nextroundprep.recruiter.dto.RecruiterSessionView;
import com.nextroundprep.results.repository.AssessmentResultRepository;
import com.nextroundprep.security.AppUserPrincipal;
import java.util.Comparator;
import java.util.List;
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
    private final CandidateAnswerRepository answers;
    private final SessionAccessGuard access;

    public RecruiterService(
            AssessmentSessionRepository sessions,
            AssessmentResultRepository results,
            CandidateAnswerRepository answers,
            SessionAccessGuard access) {
        this.sessions = sessions;
        this.results = results;
        this.answers = answers;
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
     * The candidate's answers for one session, in the order they were served.
     *
     * <p>Access goes through the shared guard rather than the organisation
     * filter used by the queue, so an administrator keeps their unscoped view
     * and a recruiter from another organisation is refused outright instead of
     * receiving an empty list that looks like an empty session.
     */
    @Transactional(readOnly = true)
    public List<RecruiterAnswerView> answers(UUID sessionId, AppUserPrincipal principal) {
        access.requireReadable(sessionId, principal);
        return answers.findBySessionId(sessionId).stream()
                .map(RecruiterAnswerView::of)
                .sorted(Comparator.comparingInt(RecruiterAnswerView::displayOrder))
                .toList();
    }

    /**
     * The organisation filter to apply, or {@code null} for an administrator,
     * who is not scoped.
     */
    private UUID scopeFor(AppUserPrincipal principal) {
        if (principal.isAdmin()) {
            return null;
        }
        // Managers may see organization-level candidate summaries, but only
        // within their own organization. Answer-level review remains recruiter-only.
        return access
                .organisationOf(principal)
                .orElseThrow(
                        () ->
                                new ForbiddenException(
                                        "This account is not attached to an organisation, so it has no candidates to review"));
    }
}
