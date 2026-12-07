package com.nextroundprep.results.service;

import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.EvaluationSource;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.assessment.service.SessionAccessGuard;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.results.dto.RubricResponse;
import com.nextroundprep.results.dto.RubricScoreRequest;
import com.nextroundprep.results.dto.RubricScoreResponse;
import com.nextroundprep.results.entity.BehavioralRubric;
import com.nextroundprep.results.entity.BehavioralRubricScore;
import com.nextroundprep.results.repository.BehavioralRubricRepository;
import com.nextroundprep.results.repository.BehavioralRubricScoreRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rubric-based marking of behavioral answers (spec 9C).
 *
 * <p>Marking is a reviewer action. There is no automatic path that produces a
 * final behavioral score, because the signal a machine can extract from a
 * free-text story is weak and the cost of being confidently wrong about
 * someone's competence is high.
 *
 * <p>What the platform will not do, and has no field for: infer personality,
 * read emotion, score accent or fluency, or use any protected characteristic.
 */
@Service
public class BehavioralScoringService {

    private final BehavioralRubricRepository rubrics;
    private final BehavioralRubricScoreRepository scores;
    private final CandidateAnswerRepository answers;
    private final SessionAccessGuard access;

    public BehavioralScoringService(
            BehavioralRubricRepository rubrics,
            BehavioralRubricScoreRepository scores,
            CandidateAnswerRepository answers,
            SessionAccessGuard access) {
        this.rubrics = rubrics;
        this.scores = scores;
        this.answers = answers;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<RubricResponse> activeRubrics() {
        return rubrics.findByActiveTrueOrderByCompetencyAscNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RubricScoreResponse> scoresFor(UUID answerId, AppUserPrincipal principal) {
        requireReadableAnswer(answerId, principal);
        return scores.findByAnswerId(answerId).stream().map(this::toResponse).toList();
    }

    /**
     * Resolves an answer and proves the caller may read the session it belongs
     * to.
     *
     * <p>Holding an answer id is not authority: a reviewer who once saw a
     * session must not keep access to it after the candidate leaves their
     * organisation. The guard answers 404 rather than 403, so an id cannot be
     * probed for existence either.
     */
    private CandidateAnswer requireReadableAnswer(UUID answerId, AppUserPrincipal principal) {
        CandidateAnswer answer =
                answers.findById(answerId).orElseThrow(() -> NotFoundException.of("Answer"));
        UUID sessionId = answer.getAssessmentQuestion().getSection().getSession().getId();
        access.requireReadable(sessionId, principal);
        return answer;
    }

    /**
     * Records or replaces a reviewer's mark.
     *
     * <p>The answer's evaluation source becomes {@code HUMAN} and its review
     * flag clears, so a later recomputation treats the behavioral section as
     * genuinely marked rather than provisional.
     */
    @Transactional
    public RubricScoreResponse score(
            UUID answerId, RubricScoreRequest request, User reviewer, AppUserPrincipal principal) {
        CandidateAnswer answer = requireReadableAnswer(answerId, principal);

        SectionType sectionType = answer.getAssessmentQuestion().getSection().getSectionType();
        if (sectionType != SectionType.BEHAVIORAL) {
            throw ValidationException.field(
                    "answerId", "Rubric scoring applies to behavioral answers only");
        }

        BehavioralRubric rubric =
                rubrics.findById(request.rubricId())
                        .orElseThrow(() -> NotFoundException.of("Rubric"));
        if (!rubric.isActive()) {
            throw ValidationException.field("rubricId", "This rubric is no longer in use");
        }
        if (request.score().compareTo(rubric.getMaxScore()) > 0) {
            throw ValidationException.field(
                    "score", "Score cannot exceed the rubric maximum of " + rubric.getMaxScore());
        }

        BehavioralRubricScore mark =
                scores.findByCandidateAnswerIdAndRubricId(answerId, rubric.getId())
                        .orElseGet(
                                () -> new BehavioralRubricScore(answer, rubric, request.score()));

        mark.setScore(request.score());
        mark.setMaxScore(rubric.getMaxScore());
        mark.setEvidence(request.evidence());
        mark.setRationale(request.rationale());
        mark.reviewedBy(reviewer);

        BehavioralRubricScore saved = scores.save(mark);

        answer.setEvaluationSource(EvaluationSource.HUMAN);
        answer.setRequiresHumanReview(false);
        answer.setAutoScored(false);
        answers.save(answer);

        return toResponse(saved);
    }

    private RubricResponse toResponse(BehavioralRubric rubric) {
        return new RubricResponse(
                rubric.getId(),
                rubric.getCode(),
                rubric.getCompetency(),
                rubric.getName(),
                rubric.getDescription(),
                rubric.getMaxScore(),
                rubric.getCriteriaJson(),
                rubric.isActive());
    }

    private RubricScoreResponse toResponse(BehavioralRubricScore mark) {
        BehavioralRubric rubric = mark.getRubric();
        return new RubricScoreResponse(
                mark.getId(),
                rubric.getId(),
                rubric.getCode(),
                rubric.getCompetency(),
                rubric.getName(),
                mark.getScore(),
                mark.getMaxScore(),
                mark.getEvidence(),
                mark.getRationale(),
                mark.isAiAssisted(),
                mark.getReviewedAt() != null,
                mark.getReviewedAt());
    }
}
