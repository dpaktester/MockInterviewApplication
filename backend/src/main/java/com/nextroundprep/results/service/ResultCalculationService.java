package com.nextroundprep.results.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.coding.entity.CodeSubmission;
import com.nextroundprep.coding.entity.SubmissionStatus;
import com.nextroundprep.coding.repository.CodeSubmissionRepository;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.results.dto.CalculationStepView;
import com.nextroundprep.results.entity.AssessmentResult;
import com.nextroundprep.results.entity.BehavioralRubricScore;
import com.nextroundprep.results.entity.DifficultyScore;
import com.nextroundprep.results.entity.ReadinessLevel;
import com.nextroundprep.results.entity.SkillScore;
import com.nextroundprep.results.entity.TopicScore;
import com.nextroundprep.results.repository.AssessmentResultRepository;
import com.nextroundprep.results.repository.BehavioralRubricScoreRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns a finished interview into a result (spec 11).
 *
 * <p>The computation is a pure function of the stored answers, submissions and
 * rubric marks: calling it twice produces the same row. That matters because a
 * reviewer who marks a behavioral answer after the fact must be able to trigger
 * a recomputation without the score drifting.
 *
 * <p>Every arithmetic step is also recorded as a {@link CalculationStepView} so
 * the UI can show the derivation. A score the candidate cannot check is not
 * feedback, it is an assertion.
 */
@Service
public class ResultCalculationService {

    private static final Logger log = LoggerFactory.getLogger(ResultCalculationService.class);

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int SCALE = 3;

    /** At or above this percentage a skill is reported as a strength. */
    private static final BigDecimal STRENGTH_THRESHOLD = new BigDecimal("75");

    /** Below this percentage a skill is reported as needing work. */
    private static final BigDecimal IMPROVEMENT_THRESHOLD = new BigDecimal("55");

    private final CandidateAnswerRepository answers;
    private final CodeSubmissionRepository submissions;
    private final BehavioralRubricScoreRepository rubricScores;
    private final AssessmentResultRepository results;
    private final ObjectMapper objectMapper;

    public ResultCalculationService(
            CandidateAnswerRepository answers,
            CodeSubmissionRepository submissions,
            BehavioralRubricScoreRepository rubricScores,
            AssessmentResultRepository results,
            ObjectMapper objectMapper) {
        this.answers = answers;
        this.submissions = submissions;
        this.rubricScores = rubricScores;
        this.results = results;
        this.objectMapper = objectMapper;
    }

    /** Computes, persists and returns the result for a session. */
    @Transactional
    public AssessmentResult compute(AssessmentSession session) {
        AssessmentResult result =
                results.findBySessionId(session.getId())
                        .orElseGet(() -> new AssessmentResult(session));
        result.clearBreakdowns();

        Map<UUID, CandidateAnswer> answerByQuestion =
                answers.findBySessionId(session.getId()).stream()
                        .collect(
                                Collectors.toMap(
                                        a -> a.getAssessmentQuestion().getId(), a -> a, (a, b) -> a));

        Map<UUID, CodeSubmission> codingByQuestion = latestCodingSubmissions(session.getId());
        Map<UUID, List<BehavioralRubricScore>> rubricsByAnswer =
                rubricScores.findBySessionId(session.getId()).stream()
                        .collect(Collectors.groupingBy(s -> s.getCandidateAnswer().getId()));

        Accumulator objective = new Accumulator();
        Accumulator coding = new Accumulator();
        Accumulator behavioral = new Accumulator();

        Map<UUID, SkillScore> bySkill = new LinkedHashMap<>();
        Map<String, TopicScore> byTopic = new LinkedHashMap<>();
        Map<Difficulty, DifficultyScore> byDifficulty = new EnumMap<>(Difficulty.class);

        int totalTime = 0;
        int attempted = 0;
        boolean needsReview = false;
        List<CodeSubmission> codingForFeedback = new ArrayList<>();

        for (AssessmentQuestion served : session.getQuestions()) {
            SectionType sectionType = served.getSection().getSectionType();
            CandidateAnswer answer = answerByQuestion.get(served.getId());
            BigDecimal max = served.getMaxScore();

            QuestionOutcome outcome =
                    switch (sectionType) {
                        case OBJECTIVE -> objectiveOutcome(answer, max);
                        case CODING -> codingOutcome(
                                answer, codingByQuestion.get(served.getId()), max, codingForFeedback);
                        case BEHAVIORAL -> behavioralOutcome(
                                answer,
                                answer == null
                                        ? List.of()
                                        : rubricsByAnswer.getOrDefault(answer.getId(), List.of()),
                                max);
                    };

            switch (sectionType) {
                case OBJECTIVE -> objective.add(outcome, max);
                case CODING -> coding.add(outcome, max);
                case BEHAVIORAL -> behavioral.add(outcome, max);
            }

            if (outcome.attempted()) {
                attempted++;
            }
            needsReview |= outcome.needsReview();
            totalTime += answer == null ? 0 : answer.getTimeSpentSeconds();

            accumulateBreakdowns(served, outcome, max, bySkill, byTopic, byDifficulty);
        }

        applySectionTotals(result, objective, coding, behavioral);
        List<CalculationStepView> steps =
                applyWeightedOverall(result, session, objective, coding, behavioral);

        bySkill.values().forEach(result::addSkillScore);
        byTopic.values().forEach(result::addTopicScore);
        byDifficulty.values().forEach(result::addDifficultyScore);

        result.setTotalTimeSeconds(totalTime);
        result.setQuestionsAttempted(attempted);
        result.setQuestionsTotal(session.getQuestions().size());
        result.setRequiresHumanReview(needsReview);
        result.setCodingTestPassRate(codingPassRate(codingForFeedback));
        result.setReadinessLevel(
                ReadinessLevel.forPercentage(result.getOverallPercentage().doubleValue()));
        result.setComputedAt(java.time.Instant.now());

        result.setCalculationBreakdownJson(write(steps));
        result.setStrengthsJson(write(strengths(bySkill.values(), byTopic.values())));
        result.setImprovementsJson(
                write(improvements(bySkill.values(), byDifficulty.values(), codingForFeedback)));
        result.setRecommendedTopicsJson(write(recommendedTopics(byTopic.values(), bySkill.values())));

        AssessmentResult saved = results.save(result);
        log.debug(
                "Computed result for session {}: {}%, readiness {}",
                session.getId(), saved.getOverallPercentage(), saved.getReadinessLevel());
        return saved;
    }

    // -----------------------------------------------------------------------
    // Per-question outcomes
    // -----------------------------------------------------------------------

    /** What one served question contributed. */
    private record QuestionOutcome(
            BigDecimal awarded, boolean attempted, boolean correct, boolean needsReview) {

        static QuestionOutcome unattempted() {
            return new QuestionOutcome(BigDecimal.ZERO, false, false, false);
        }
    }

    private QuestionOutcome objectiveOutcome(CandidateAnswer answer, BigDecimal max) {
        if (answer == null || !answer.isAttempted()) {
            return QuestionOutcome.unattempted();
        }
        BigDecimal awarded =
                answer.getAwardedScore() == null ? BigDecimal.ZERO : answer.getAwardedScore();
        return new QuestionOutcome(
                awarded, true, Boolean.TRUE.equals(answer.getCorrect()), answer.isRequiresHumanReview());
    }

    /**
     * Coding credit comes from the sandbox, not from the answer row.
     *
     * <p>A human score on the answer wins when present: a reviewer who has
     * read the code outranks a test harness that only knows pass/fail.
     */
    private QuestionOutcome codingOutcome(
            CandidateAnswer answer,
            CodeSubmission submission,
            BigDecimal max,
            List<CodeSubmission> collector) {

        if (answer != null && answer.getAwardedScore() != null && answer.isAutoScored() == false) {
            return new QuestionOutcome(
                    answer.getAwardedScore(), true, isFullMarks(answer.getAwardedScore(), max), false);
        }
        if (submission == null) {
            // No submission and no human mark. If the candidate typed code but
            // never submitted it, that still needs a look.
            boolean typed = answer != null && answer.isAttempted();
            return new QuestionOutcome(BigDecimal.ZERO, typed, false, typed);
        }

        collector.add(submission);
        boolean allTestsPassed =
                submission.getStatus() == SubmissionStatus.COMPLETED
                        && submission.getTotalTests() > 0
                        && submission.getPassedTests() == submission.getTotalTests();
        // A completed submission that passed every test is a full-credit
        // answer even if the persisted decimal score was rounded differently
        // from the served question's max score.
        BigDecimal awarded =
                allTestsPassed
                        ? max
                        : (submission.getScore() == null ? BigDecimal.ZERO : submission.getScore());
        return new QuestionOutcome(awarded, true, allTestsPassed, false);
    }

    /**
     * Behavioral credit is the weighted mean of the rubric fractions.
     *
     * <p>An unmarked behavioral answer scores nothing <em>and</em> flags the
     * result for review, rather than being guessed at. Marking it later and
     * recomputing is the intended path.
     */
    private QuestionOutcome behavioralOutcome(
            CandidateAnswer answer, List<BehavioralRubricScore> marks, BigDecimal max) {

        if (answer == null || !answer.isAttempted()) {
            return QuestionOutcome.unattempted();
        }
        if (marks.isEmpty()) {
            return new QuestionOutcome(BigDecimal.ZERO, true, false, true);
        }

        BigDecimal sum = BigDecimal.ZERO;
        for (BehavioralRubricScore mark : marks) {
            sum = sum.add(mark.fraction());
        }
        BigDecimal mean = sum.divide(new BigDecimal(marks.size()), 6, RoundingMode.HALF_UP);
        BigDecimal awarded = max.multiply(mean).setScale(2, RoundingMode.HALF_UP);

        // An advisory (AI-assisted, unreviewed) mark still counts, but the
        // report must say the number is provisional.
        boolean provisional = marks.stream().anyMatch(BehavioralRubricScore::isAiAssisted);
        return new QuestionOutcome(
                awarded, true, mean.compareTo(new BigDecimal("0.8")) >= 0, provisional);
    }

    private boolean isFullMarks(BigDecimal awarded, BigDecimal max) {
        return max.signum() > 0 && awarded.compareTo(max) >= 0;
    }

    private Map<UUID, CodeSubmission> latestCodingSubmissions(UUID sessionId) {
        Map<UUID, CodeSubmission> latest = new LinkedHashMap<>();
        for (CodeSubmission submission : submissions.findScoredBySessionId(sessionId)) {
            if (submission.getAssessmentQuestion() == null) {
                continue;
            }
            // The query is ascending by time, so the last write wins and the
            // candidate is credited with their best-known final attempt.
            latest.put(submission.getAssessmentQuestion().getId(), submission);
        }
        return latest;
    }

    // -----------------------------------------------------------------------
    // Aggregation
    // -----------------------------------------------------------------------

    /** Running totals for one section. */
    private static final class Accumulator {
        private BigDecimal score = BigDecimal.ZERO;
        private BigDecimal max = BigDecimal.ZERO;
        private int questions = 0;

        void add(QuestionOutcome outcome, BigDecimal questionMax) {
            score = score.add(outcome.awarded());
            max = max.add(questionMax);
            questions++;
        }

        boolean selected() {
            return questions > 0;
        }

        /** 0..1, floored at zero so negative marking cannot invert a section. */
        BigDecimal fraction() {
            if (max.signum() <= 0) {
                return BigDecimal.ZERO;
            }
            BigDecimal raw = score.max(BigDecimal.ZERO).divide(max, 6, RoundingMode.HALF_UP);
            return raw.min(BigDecimal.ONE);
        }

        BigDecimal percentage() {
            return fraction().multiply(HUNDRED).setScale(SCALE, RoundingMode.HALF_UP);
        }
    }

    private void accumulateBreakdowns(
            AssessmentQuestion served,
            QuestionOutcome outcome,
            BigDecimal max,
            Map<UUID, SkillScore> bySkill,
            Map<String, TopicScore> byTopic,
            Map<Difficulty, DifficultyScore> byDifficulty) {

        Question question = served.getQuestion();
        Skill skill = question.getPrimarySkill();
        if (skill != null) {
            bySkill.computeIfAbsent(skill.getId(), id -> new SkillScore(skill))
                    .accumulate(outcome.awarded(), max, outcome.attempted(), outcome.correct());
        }

        String topic = question.getTopic();
        if (topic != null && !topic.isBlank()) {
            byTopic.computeIfAbsent(topic, TopicScore::new)
                    .accumulate(outcome.awarded(), max, outcome.attempted(), outcome.correct());
        }

        byDifficulty
                .computeIfAbsent(served.getAssignedDifficulty(), DifficultyScore::new)
                .accumulate(outcome.awarded(), max, outcome.attempted(), outcome.correct());
    }

    private void applySectionTotals(
            AssessmentResult result, Accumulator objective, Accumulator coding, Accumulator behavioral) {

        result.setObjectiveScore(objective.selected() ? scaled(objective.score) : null);
        result.setObjectiveMax(objective.selected() ? scaled(objective.max) : null);
        result.setCodingScore(coding.selected() ? scaled(coding.score) : null);
        result.setCodingMax(coding.selected() ? scaled(coding.max) : null);
        result.setBehavioralScore(behavioral.selected() ? scaled(behavioral.score) : null);
        result.setBehavioralMax(behavioral.selected() ? scaled(behavioral.max) : null);
    }

    /**
     * Normalises the configured weights across the sections that were actually
     * used, then combines them.
     *
     * <p>This is the step the spec calls out explicitly: an objective-only
     * interview must score out of 100, not out of the 30 its objective weight
     * would otherwise allow.
     */
    private List<CalculationStepView> applyWeightedOverall(
            AssessmentResult result,
            AssessmentSession session,
            Accumulator objective,
            Accumulator coding,
            Accumulator behavioral) {

        Map<String, BigDecimal> configured = new LinkedHashMap<>();
        configured.put("OBJECTIVE", nullToZero(session.getObjectiveWeight()));
        configured.put("CODING", nullToZero(session.getCodingWeight()));
        configured.put("BEHAVIORAL", nullToZero(session.getBehavioralWeight()));

        Map<String, Accumulator> sections = new LinkedHashMap<>();
        sections.put("OBJECTIVE", objective);
        sections.put("CODING", coding);
        sections.put("BEHAVIORAL", behavioral);

        BigDecimal activeWeight = BigDecimal.ZERO;
        for (Map.Entry<String, Accumulator> entry : sections.entrySet()) {
            if (entry.getValue().selected()) {
                activeWeight = activeWeight.add(configured.get(entry.getKey()));
            }
        }

        List<CalculationStepView> steps = new ArrayList<>();
        Map<String, BigDecimal> normalized = new LinkedHashMap<>();
        BigDecimal overallPercentage = BigDecimal.ZERO;

        for (Map.Entry<String, Accumulator> entry : sections.entrySet()) {
            String name = entry.getKey();
            Accumulator section = entry.getValue();
            if (!section.selected()) {
                normalized.put(name, BigDecimal.ZERO);
                steps.add(
                        new CalculationStepView(
                                name + " section",
                                "not selected",
                                "excluded",
                                "Its configured weight of "
                                        + configured.get(name).stripTrailingZeros().toPlainString()
                                        + "% was redistributed across the selected sections."));
                continue;
            }

            BigDecimal share =
                    activeWeight.signum() <= 0
                            ? BigDecimal.ZERO
                            : configured
                                    .get(name)
                                    .multiply(HUNDRED)
                                    .divide(activeWeight, SCALE, RoundingMode.HALF_UP);
            normalized.put(name, share);

            BigDecimal contribution =
                    section.fraction().multiply(share).setScale(SCALE, RoundingMode.HALF_UP);
            overallPercentage = overallPercentage.add(contribution);

            steps.add(
                    new CalculationStepView(
                            name + " section",
                            plain(section.score)
                                    + " / "
                                    + plain(section.max)
                                    + " = "
                                    + plain(section.percentage())
                                    + "%, weighted at "
                                    + plain(share)
                                    + "%",
                            plain(contribution) + " points",
                            "Configured weight "
                                    + plain(configured.get(name))
                                    + "%, normalised to "
                                    + plain(share)
                                    + "% because the selected sections total "
                                    + plain(activeWeight)
                                    + "%."));
        }

        overallPercentage = overallPercentage.setScale(SCALE, RoundingMode.HALF_UP);
        overallPercentage = overallPercentage.max(BigDecimal.ZERO).min(HUNDRED);

        BigDecimal rawScore = objective.score.add(coding.score).add(behavioral.score);
        BigDecimal rawMax = objective.max.add(coding.max).add(behavioral.max);

        result.setOverallPercentage(overallPercentage);
        result.setOverallScore(scaled(rawScore.max(BigDecimal.ZERO)));
        result.setWeightsAppliedJson(write(normalized));

        steps.add(
                new CalculationStepView(
                        "Overall",
                        "sum of weighted section contributions",
                        plain(overallPercentage) + "%",
                        "Raw marks across all sections: "
                                + plain(rawScore)
                                + " / "
                                + plain(rawMax)
                                + ". The overall percentage uses the normalised section weights, "
                                + "not the raw mark total, so a heavily weighted short section "
                                + "still counts for its full share."));
        return steps;
    }

    private BigDecimal codingPassRate(List<CodeSubmission> codingSubmissions) {
        if (codingSubmissions.isEmpty()) {
            return null;
        }
        int total = 0;
        int passed = 0;
        for (CodeSubmission submission : codingSubmissions) {
            total += submission.getTotalTests();
            passed += submission.getPassedTests();
        }
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(passed)
                .multiply(HUNDRED)
                .divide(new BigDecimal(total), SCALE, RoundingMode.HALF_UP);
    }

    // -----------------------------------------------------------------------
    // Narrative
    // -----------------------------------------------------------------------

    private List<String> strengths(
            Iterable<SkillScore> skills, Iterable<TopicScore> topics) {
        List<String> out = new ArrayList<>();
        List<SkillScore> ranked = new ArrayList<>();
        skills.forEach(ranked::add);
        ranked.sort(Comparator.comparing(SkillScore::getPercentage).reversed());

        for (SkillScore skill : ranked) {
            if (skill.getQuestionsAttempted() == 0
                    || skill.getPercentage().compareTo(STRENGTH_THRESHOLD) < 0) {
                continue;
            }
            out.add(
                    skill.getSkill().getName()
                            + " — "
                            + plain(skill.getPercentage())
                            + "% across "
                            + skill.getQuestionsAttempted()
                            + " attempted question(s)");
            if (out.size() == 5) {
                break;
            }
        }

        if (out.isEmpty()) {
            for (TopicScore topic : topics) {
                if (topic.getQuestionsCorrect() > 0) {
                    out.add(
                            "Answered correctly on "
                                    + topic.getTopic()
                                    + " ("
                                    + topic.getQuestionsCorrect()
                                    + " question(s))");
                }
                if (out.size() == 3) {
                    break;
                }
            }
        }
        return out;
    }

    private List<String> improvements(
            Iterable<SkillScore> skills,
            Iterable<DifficultyScore> difficulties,
            List<CodeSubmission> codingSubmissions) {

        List<String> out = new ArrayList<>();
        List<SkillScore> ranked = new ArrayList<>();
        skills.forEach(ranked::add);
        ranked.sort(Comparator.comparing(SkillScore::getPercentage));

        for (SkillScore skill : ranked) {
            if (skill.getPercentage().compareTo(IMPROVEMENT_THRESHOLD) >= 0) {
                continue;
            }
            out.add(
                    skill.getSkill().getName()
                            + " — "
                            + plain(skill.getPercentage())
                            + "%, "
                            + skill.getQuestionsCorrect()
                            + " of "
                            + skill.getQuestionsAttempted()
                            + " attempted question(s) correct");
            if (out.size() == 5) {
                break;
            }
        }

        for (DifficultyScore difficulty : difficulties) {
            if (difficulty.getQuestionsAttempted() > 0
                    && difficulty.getPercentage().compareTo(new BigDecimal("40")) < 0) {
                out.add(
                        "Performance drops sharply on "
                                + difficulty.getDifficulty().name().toLowerCase()
                                + " questions ("
                                + plain(difficulty.getPercentage())
                                + "%)");
            }
        }

        out.addAll(codeQualityFeedback(codingSubmissions));
        return out;
    }

    /**
     * Observations about the code that was actually run.
     *
     * <p>Each line is a statement of fact drawn from the sandbox result — a
     * timeout, a compile failure, an unhandled exception. The platform does not
     * pretend to judge style or readability it has not measured.
     */
    public List<String> codeQualityFeedback(List<CodeSubmission> codingSubmissions) {
        List<String> out = new ArrayList<>();
        if (codingSubmissions.isEmpty()) {
            return out;
        }

        long timeouts =
                codingSubmissions.stream()
                        .filter(s -> s.getStatus() == SubmissionStatus.TIME_LIMIT_EXCEEDED)
                        .count();
        long compileErrors =
                codingSubmissions.stream()
                        .filter(s -> s.getStatus() == SubmissionStatus.COMPILE_ERROR)
                        .count();
        long runtimeErrors =
                codingSubmissions.stream()
                        .filter(s -> s.getStatus() == SubmissionStatus.RUNTIME_ERROR)
                        .count();
        long partial =
                codingSubmissions.stream()
                        .filter(s -> s.getStatus() == SubmissionStatus.COMPLETED)
                        .filter(s -> s.getTotalTests() > 0 && s.getPassedTests() < s.getTotalTests())
                        .count();

        if (timeouts > 0) {
            out.add(
                    timeouts
                            + " coding submission(s) exceeded the time limit. Review the "
                            + "algorithmic complexity of the approach rather than micro-optimising.");
        }
        if (compileErrors > 0) {
            out.add(
                    compileErrors
                            + " coding submission(s) failed to compile. Compile locally before "
                            + "submitting under time pressure.");
        }
        if (runtimeErrors > 0) {
            out.add(
                    runtimeErrors
                            + " coding submission(s) threw at runtime. Check boundary inputs: "
                            + "empty input, single element, and maximum size.");
        }
        if (partial > 0) {
            out.add(
                    partial
                            + " coding submission(s) passed some but not all hidden tests, which "
                            + "usually points at an unhandled edge case rather than a wrong approach.");
        }
        return out;
    }

    private List<String> recommendedTopics(
            Iterable<TopicScore> topics, Iterable<SkillScore> skills) {
        List<TopicScore> ranked = new ArrayList<>();
        topics.forEach(ranked::add);
        ranked.sort(Comparator.comparing(TopicScore::getPercentage));

        List<String> out = new ArrayList<>();
        for (TopicScore topic : ranked) {
            if (topic.getPercentage().compareTo(new BigDecimal("70")) >= 0) {
                continue;
            }
            out.add(topic.getTopic());
            if (out.size() == 6) {
                break;
            }
        }

        if (out.isEmpty()) {
            // Everything was strong. Recommend the weakest skill anyway so the
            // candidate always has a next step rather than an empty panel.
            List<SkillScore> rankedSkills = new ArrayList<>();
            skills.forEach(rankedSkills::add);
            rankedSkills.sort(Comparator.comparing(SkillScore::getPercentage));
            rankedSkills.stream()
                    .findFirst()
                    .ifPresent(s -> out.add(s.getSkill().getName() + " at a harder difficulty"));
        }
        return out;
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private BigDecimal scaled(BigDecimal value) {
        return value == null ? null : value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String plain(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0).toPlainString() : stripped.toPlainString();
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            // Losing the explanation must not lose the score, but it is a bug.
            log.warn("Could not serialise result detail: {}", e.getMessage());
            return null;
        }
    }
}
