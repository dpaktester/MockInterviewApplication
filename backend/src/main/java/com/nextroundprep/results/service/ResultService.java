package com.nextroundprep.results.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.results.dto.BucketScoreView;
import com.nextroundprep.results.dto.CalculationStepView;
import com.nextroundprep.results.dto.PracticeSuggestionView;
import com.nextroundprep.results.dto.ProgressPointResponse;
import com.nextroundprep.results.dto.ResultResponse;
import com.nextroundprep.results.dto.SectionScoreView;
import com.nextroundprep.results.dto.SkillScoreView;
import com.nextroundprep.results.entity.AssessmentResult;
import com.nextroundprep.results.entity.ReadinessLevel;
import com.nextroundprep.results.repository.AssessmentResultRepository;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads results back out for the dashboard, the exports and the progress
 * chart.
 *
 * <p>Access is checked here, once, rather than in each controller method: a
 * candidate sees their own results, an administrator sees any, and anybody
 * else gets a {@code 404} rather than a {@code 403} so result ids cannot be
 * probed for existence.
 */
@Service
public class ResultService {

    private static final Logger log = LoggerFactory.getLogger(ResultService.class);
    private static final int MAX_SUGGESTIONS = 8;

    private final AssessmentResultRepository results;
    private final AssessmentSessionRepository sessions;
    private final QuestionRepository questions;
    private final ResultCalculationService calculator;
    private final UserRepository users;
    private final ObjectMapper objectMapper;

    public ResultService(
            AssessmentResultRepository results,
            AssessmentSessionRepository sessions,
            QuestionRepository questions,
            ResultCalculationService calculator,
            UserRepository users,
            ObjectMapper objectMapper) {
        this.results = results;
        this.sessions = sessions;
        this.questions = questions;
        this.calculator = calculator;
        this.users = users;
        this.objectMapper = objectMapper;
    }

    /**
     * The result for a session, computing it on first read.
     *
     * <p>Lazy computation rather than a hook on submit keeps the submit path
     * fast and means a result is never permanently missing because one
     * post-submit step failed.
     */
    @Transactional
    public ResultResponse forSession(UUID sessionId, AppUserPrincipal principal) {
        AssessmentSession session = loadAuthorised(sessionId, principal);

        if (session.getStatus() != SessionStatus.SUBMITTED
                && session.getStatus() != SessionStatus.COMPLETED
                && session.getStatus() != SessionStatus.EXPIRED) {
            throw ValidationException.field(
                    "sessionId", "Results are available once the interview has been submitted");
        }

        AssessmentResult result =
                results.findBySessionId(sessionId).orElseGet(() -> calculator.compute(session));
        return toResponse(session, result);
    }

    /** Forces a recomputation, used after a reviewer marks behavioral answers. */
    @Transactional
    public ResultResponse recompute(UUID sessionId, AppUserPrincipal principal) {
        AssessmentSession session = loadAuthorised(sessionId, principal);
        return toResponse(session, calculator.compute(session));
    }

    /** The candidate's own results over time, oldest first. */
    @Transactional(readOnly = true)
    public List<ProgressPointResponse> progress(UUID candidateId, AppUserPrincipal principal) {
        if (!principal.isAdmin() && !principal.id().equals(candidateId)) {
            throw NotFoundException.of("Candidate");
        }
        return results.historyForCandidate(candidateId).stream()
                .map(
                        r ->
                                new ProgressPointResponse(
                                        r.getSession().getId(),
                                        r.getSession().getTitle(),
                                        r.getSession().getCompletedAt() == null
                                                ? r.getComputedAt()
                                                : r.getSession().getCompletedAt(),
                                        r.getOverallPercentage(),
                                        percentage(r.getObjectiveScore(), r.getObjectiveMax()),
                                        percentage(r.getCodingScore(), r.getCodingMax()),
                                        percentage(r.getBehavioralScore(), r.getBehavioralMax()),
                                        r.getReadinessLevel().name()))
                .toList();
    }

    /** Loads the raw entity for the exporters, with the same access rules. */
    @Transactional
    public AssessmentResult entityForSession(UUID sessionId, AppUserPrincipal principal) {
        AssessmentSession session = loadAuthorised(sessionId, principal);
        return results.findBySessionId(sessionId).orElseGet(() -> calculator.compute(session));
    }

    private AssessmentSession loadAuthorised(UUID sessionId, AppUserPrincipal principal) {
        AssessmentSession session =
                sessions.findDetailById(sessionId).orElseThrow(() -> NotFoundException.of("Session"));
        if (principal.isAdmin() || session.isOwnedBy(principal.id())) {
            return session;
        }
        if (principal.hasRole(RoleCode.ROLE_RECRUITER) && sharesOrganisation(session, principal)) {
            return session;
        }
        // 404 rather than 403: another candidate's session should not be
        // confirmable by id.
        throw NotFoundException.of("Session");
    }

    /**
     * A recruiter may review results inside their own organisation only.
     *
     * <p>A session with no organisation is a candidate's private practice run,
     * so it stays invisible to recruiters however the ids line up.
     */
    private boolean sharesOrganisation(AssessmentSession session, AppUserPrincipal principal) {
        UUID sessionOrg = session.getOrganizationId();
        if (sessionOrg == null) {
            return false;
        }
        return users.findById(principal.id())
                .map(User::getOrganization)
                .map(Organization::getId)
                .filter(sessionOrg::equals)
                .isPresent();
    }

    // -----------------------------------------------------------------------
    // Mapping
    // -----------------------------------------------------------------------

    public ResultResponse toResponse(AssessmentSession session, AssessmentResult result) {
        Map<String, BigDecimal> weights = readMap(result.getWeightsAppliedJson());
        List<CalculationStepView> calculation =
                readList(result.getCalculationBreakdownJson(), new TypeReference<>() {});

        List<String> improvements = readStrings(result.getImprovementsJson());
        List<String> codeQuality =
                improvements.stream().filter(s -> s.contains("coding submission(s)")).toList();

        return new ResultResponse(
                result.getId(),
                session.getId(),
                session.getTitle(),
                session.getStatus().name(),
                result.getOverallScore(),
                result.getOverallPercentage(),
                result.getReadinessLevel().name(),
                result.getReadinessLevel().label(),
                result.getReadinessLevel().guidance(),
                section(
                        "OBJECTIVE",
                        result.getObjectiveScore(),
                        result.getObjectiveMax(),
                        session.getObjectiveWeight(),
                        weights),
                section(
                        "CODING",
                        result.getCodingScore(),
                        result.getCodingMax(),
                        session.getCodingWeight(),
                        weights),
                section(
                        "BEHAVIORAL",
                        result.getBehavioralScore(),
                        result.getBehavioralMax(),
                        session.getBehavioralWeight(),
                        weights),
                result.getCodingTestPassRate(),
                codeQuality,
                result.getTotalTimeSeconds(),
                result.getQuestionsAttempted(),
                result.getQuestionsTotal(),
                result.getSkillScores().stream()
                        .map(
                                s ->
                                        new SkillScoreView(
                                                s.getSkill().getId(),
                                                s.getSkill().getName(),
                                                s.getScore(),
                                                s.getMaxScore(),
                                                s.getPercentage(),
                                                s.getQuestionsAttempted(),
                                                s.getQuestionsCorrect()))
                        .toList(),
                result.getTopicScores().stream()
                        .map(
                                t ->
                                        new BucketScoreView(
                                                t.getTopic(),
                                                t.getScore(),
                                                t.getMaxScore(),
                                                t.getPercentage(),
                                                t.getQuestionsAttempted(),
                                                t.getQuestionsCorrect()))
                        .toList(),
                result.getDifficultyScores().stream()
                        .map(
                                d ->
                                        new BucketScoreView(
                                                d.getDifficulty().name(),
                                                d.getScore(),
                                                d.getMaxScore(),
                                                d.getPercentage(),
                                                d.getQuestionsAttempted(),
                                                d.getQuestionsCorrect()))
                        .toList(),
                readStrings(result.getStrengthsJson()),
                improvements,
                readStrings(result.getRecommendedTopicsJson()),
                suggestions(session, result),
                calculation,
                result.isRequiresHumanReview(),
                result.getComputedAt(),
                ResultResponse.DISCLAIMER);
    }

    private SectionScoreView section(
            String name,
            BigDecimal score,
            BigDecimal max,
            BigDecimal configuredWeight,
            Map<String, BigDecimal> normalized) {

        BigDecimal configured = configuredWeight == null ? BigDecimal.ZERO : configuredWeight;
        if (max == null) {
            return SectionScoreView.notSelected(name, configured);
        }
        BigDecimal share = normalized.getOrDefault(name, BigDecimal.ZERO);
        BigDecimal percentage = percentage(score, max);
        BigDecimal contribution =
                percentage == null
                        ? BigDecimal.ZERO
                        : percentage
                                .multiply(share)
                                .divide(new BigDecimal("100"), 3, RoundingMode.HALF_UP);

        return new SectionScoreView(
                name, true, score, max, percentage, configured, share, contribution);
    }

    /**
     * Follow-up questions drawn from the weakest skills and topics.
     *
     * <p>Questions already served in this session are excluded, and the view
     * carries no answer key, so a suggestion cannot be mined for the answer to
     * a question the candidate got wrong.
     */
    private List<PracticeSuggestionView> suggestions(
            AssessmentSession session, AssessmentResult result) {

        List<UUID> weakSkills =
                result.getSkillScores().stream()
                        .filter(s -> s.getPercentage().compareTo(new BigDecimal("70")) < 0)
                        .map(s -> s.getSkill().getId())
                        .toList();
        List<String> weakTopics =
                result.getTopicScores().stream()
                        .filter(t -> t.getPercentage().compareTo(new BigDecimal("70")) < 0)
                        .map(t -> t.getTopic().toLowerCase(Locale.ROOT))
                        .toList();

        if (weakSkills.isEmpty() && weakTopics.isEmpty()) {
            return List.of();
        }

        Set<UUID> seen = new LinkedHashSet<>();
        for (AssessmentQuestion served : session.getQuestions()) {
            seen.add(served.getQuestion().getId());
        }
        if (seen.isEmpty()) {
            // `not in ()` is invalid SQL, so the exclusion list is never empty.
            seen.add(UUID.randomUUID());
        }

        List<Question> candidates;
        try {
            candidates =
                    questions.findPracticeSuggestions(
                            weakSkills.isEmpty() ? List.of(UUID.randomUUID()) : weakSkills,
                            weakTopics.isEmpty() ? List.of("\u0000") : weakTopics,
                            new ArrayList<>(seen),
                            PageRequest.of(0, MAX_SUGGESTIONS));
        } catch (RuntimeException e) {
            // Suggestions are a nicety. Never fail a result because the
            // recommendation query had a bad day.
            log.warn("Could not build practice suggestions for session {}", session.getId(), e);
            return List.of();
        }

        List<PracticeSuggestionView> out = new ArrayList<>();
        for (Question question : candidates) {
            out.add(
                    new PracticeSuggestionView(
                            question.getId(),
                            question.getPublicRef(),
                            question.getQuestionText(),
                            question.getPrimarySkill() == null
                                    ? null
                                    : question.getPrimarySkill().getName(),
                            question.getTopic(),
                            question.getDifficulty().name(),
                            reasonFor(question, weakSkills, weakTopics)));
        }
        return out;
    }

    private String reasonFor(Question question, List<UUID> weakSkills, List<String> weakTopics) {
        if (question.getPrimarySkill() != null
                && weakSkills.contains(question.getPrimarySkill().getId())) {
            return "Targets " + question.getPrimarySkill().getName() + ", one of your weaker skills";
        }
        if (question.getTopic() != null
                && weakTopics.contains(question.getTopic().toLowerCase(Locale.ROOT))) {
            return "Covers " + question.getTopic() + ", a topic you scored below 70% on";
        }
        return "Related to an area flagged for improvement";
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    static BigDecimal percentage(BigDecimal score, BigDecimal max) {
        if (score == null || max == null || max.signum() <= 0) {
            return null;
        }
        return score.max(BigDecimal.ZERO)
                .multiply(new BigDecimal("100"))
                .divide(max, 3, RoundingMode.HALF_UP)
                .min(new BigDecimal("100"));
    }

    private List<String> readStrings(String json) {
        return readList(json, new TypeReference<List<String>>() {});
    }

    private <T> List<T> readList(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("Could not read stored result detail: {}", e.getMessage());
            return List.of();
        }
    }

    private Map<String, BigDecimal> readMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, BigDecimal>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    /** Exposed for the exporters so they do not duplicate the banding rule. */
    public static String readinessLabel(ReadinessLevel level) {
        return level.label();
    }
}
