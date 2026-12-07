package com.nextroundprep.results.service;

import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.service.SessionAccessGuard;
import com.nextroundprep.audit.service.AuditService;
import com.nextroundprep.common.exception.ForbiddenException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.results.dto.CandidateFeedbackRequest;
import com.nextroundprep.results.dto.CandidateFeedbackResponse;
import com.nextroundprep.results.dto.InterviewFeedbackRequest;
import com.nextroundprep.results.dto.InterviewFeedbackResponse;
import com.nextroundprep.results.entity.CandidateFeedback;
import com.nextroundprep.results.entity.InterviewFeedback;
import com.nextroundprep.results.repository.CandidateFeedbackRepository;
import com.nextroundprep.results.repository.InterviewFeedbackRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Two different things that both get called "feedback".
 *
 * <ul>
 *   <li><b>Interview feedback</b> is a recruiter's assessment of a candidate.
 *       It is confidential: readable by its author and by administrators, and
 *       never returned to the candidate whose session it describes. A
 *       recruiter who could later read a colleague's unfiltered write-up on a
 *       shared candidate would start writing for that audience instead of
 *       honestly, so visibility is per-author rather than per-organisation.
 *   <li><b>Candidate feedback</b> is the candidate's own note on how a sitting
 *       went. It is theirs; recruiters and administrators can read it on
 *       sessions they already have access to, because that is the point of
 *       leaving it.
 * </ul>
 *
 * <p>Both are upserts keyed by (session, author): submitting twice edits the
 * existing note rather than accumulating near-duplicates in a review queue.
 */
@Service
public class FeedbackService {

    private final InterviewFeedbackRepository interviewFeedback;
    private final CandidateFeedbackRepository candidateFeedback;
    private final SessionAccessGuard access;
    private final UserRepository users;
    private final AuditService audit;

    public FeedbackService(
            InterviewFeedbackRepository interviewFeedback,
            CandidateFeedbackRepository candidateFeedback,
            SessionAccessGuard access,
            UserRepository users,
            AuditService audit) {
        this.interviewFeedback = interviewFeedback;
        this.candidateFeedback = candidateFeedback;
        this.access = access;
        this.users = users;
        this.audit = audit;
    }

    // --- interview feedback (recruiter -> candidate) ----------------------

    @Transactional
    public InterviewFeedbackResponse saveInterviewFeedback(
            UUID sessionId, InterviewFeedbackRequest request, AppUserPrincipal principal) {

        AssessmentSession session = access.requireReadable(sessionId, principal);
        requireReviewer(principal);

        User recruiter = users.getReferenceById(principal.id());
        InterviewFeedback feedback =
                interviewFeedback
                        .findBySessionIdAndRecruiterId(sessionId, principal.id())
                        .orElseGet(
                                () ->
                                        new InterviewFeedback(
                                                session, recruiter, request.overallRecommendation()));

        feedback.setOverallRecommendation(request.overallRecommendation());
        feedback.setStrengths(request.strengths());
        feedback.setConcerns(request.concerns());
        feedback.setNotes(request.notes());
        feedback.setCompetencyRatingsJson(request.competencyRatingsJson());

        InterviewFeedback saved = interviewFeedback.save(feedback);
        // The recommendation is recorded; the prose is not, because an audit
        // row is read by more people than the feedback itself.
        audit.success(
                "INTERVIEW_FEEDBACK_SAVED",
                "assessment_session",
                sessionId,
                Map.of("recommendation", request.overallRecommendation().name()));
        return InterviewFeedbackResponse.from(saved);
    }

    /** Every write-up the caller is entitled to see on this session. */
    @Transactional(readOnly = true)
    public List<InterviewFeedbackResponse> interviewFeedback(
            UUID sessionId, AppUserPrincipal principal) {

        access.requireReadable(sessionId, principal);
        requireReviewer(principal);

        return interviewFeedback.findBySessionId(sessionId).stream()
                .filter(
                        feedback ->
                                principal.isAdmin()
                                        || feedback.getRecruiter().getId().equals(principal.id()))
                .map(InterviewFeedbackResponse::from)
                .toList();
    }

    // --- candidate feedback (candidate -> their own session) --------------

    @Transactional
    public CandidateFeedbackResponse saveCandidateFeedback(
            UUID sessionId, CandidateFeedbackRequest request, AppUserPrincipal principal) {

        AssessmentSession session = access.requireReadable(sessionId, principal);
        if (!session.isOwnedBy(principal.id())) {
            throw new ForbiddenException("Only the candidate who sat the session can leave a note on it");
        }

        CandidateFeedback feedback =
                candidateFeedback.findBySessionIdOrderByCreatedAtDesc(sessionId).stream()
                        .filter(existing -> existing.getAuthor().getId().equals(principal.id()))
                        .findFirst()
                        .orElseGet(
                                () ->
                                        new CandidateFeedback(
                                                session,
                                                users.getReferenceById(principal.id()),
                                                request.content()));

        feedback.setContent(request.content());
        feedback.setRating(request.rating());
        return CandidateFeedbackResponse.from(candidateFeedback.save(feedback));
    }

    @Transactional(readOnly = true)
    public List<CandidateFeedbackResponse> candidateFeedback(
            UUID sessionId, AppUserPrincipal principal) {

        access.requireReadable(sessionId, principal);
        return candidateFeedback.findBySessionIdOrderByCreatedAtDesc(sessionId).stream()
                .map(CandidateFeedbackResponse::from)
                .toList();
    }

    @Transactional
    public void deleteCandidateFeedback(UUID feedbackId, AppUserPrincipal principal) {
        CandidateFeedback feedback =
                candidateFeedback.findById(feedbackId).orElseThrow(() -> NotFoundException.of("Feedback"));
        if (!principal.isAdmin() && !feedback.getAuthor().getId().equals(principal.id())) {
            throw NotFoundException.of("Feedback");
        }
        candidateFeedback.delete(feedback);
    }

    private void requireReviewer(AppUserPrincipal principal) {
        if (!principal.isAdmin() && !principal.hasRole(RoleCode.ROLE_RECRUITER)) {
            throw new ForbiddenException("Interview feedback is written by recruiters");
        }
    }
}
