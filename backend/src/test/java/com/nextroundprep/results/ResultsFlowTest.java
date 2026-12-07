package com.nextroundprep.results;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.assessment.dto.InterviewConfigRequest;
import com.nextroundprep.assessment.dto.SaveAnswerRequest;
import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.entity.SessionMode;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.results.dto.ResultResponse;
import com.nextroundprep.results.dto.RubricScoreRequest;
import com.nextroundprep.results.entity.BehavioralRubric;
import com.nextroundprep.results.entity.QuestionBehavioralRubric;
import com.nextroundprep.results.entity.ReadinessLevel;
import com.nextroundprep.results.repository.BehavioralRubricRepository;
import com.nextroundprep.results.repository.QuestionBehavioralRubricRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Behaviour tests for scoring, reporting and behavioral rubric marking.
 *
 * <p>The properties worth protecting here are: the reported number can always
 * be re-derived from the shown steps, an absent section does not quietly cost
 * the candidate marks, an unmarked behavioral answer is flagged rather than
 * silently treated as a final zero, and no result crosses a candidate
 * boundary.
 */
class ResultsFlowTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private JobFamilyRepository jobFamilyRepository;
    @Autowired private JobRoleRepository jobRoleRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private BehavioralRubricRepository rubricRepository;
    @Autowired private QuestionBehavioralRubricRepository questionRubricRepository;
    @Autowired private CandidateAnswerRepository answerRepository;

    private Skill java;
    private JobRole jobRole;
    private User candidate;
    private User otherCandidate;
    private User admin;
    private BehavioralRubric rubric;

    @BeforeEach
    void seedFixtures() {
        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        java = skillRepository.save(new Skill(category, "JAVA", "Java"));

        JobFamily family = jobFamilyRepository.save(new JobFamily("ENG", "Engineering"));
        jobRole = jobRoleRepository.save(new JobRole(family, "BE_ENG", "Backend Engineer"));

        candidate = createUser("results-candidate@example.com", RoleCode.ROLE_CANDIDATE);
        otherCandidate = createUser("results-other@example.com", RoleCode.ROLE_CANDIDATE);
        admin = createUser("results-admin@example.com", RoleCode.ROLE_ADMIN);

        BehavioralRubric star = new BehavioralRubric("STAR", "Communication", "STAR structure");
        star.setDescription("Situation, task, action, result");
        star.setMaxScore(new BigDecimal("5.00"));
        rubric = rubricRepository.save(star);

        for (int i = 0; i < 12; i++) {
            approvedMcq("Java objective question number " + i, Difficulty.values()[i % 4]);
        }
    }

    // --- scoring ----------------------------------------------------------

    @Test
    @DisplayName("an all-correct objective interview scores 100% and reads as strong")
    void allCorrectScoresFull() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallPercentage").value(100.00))
                .andExpect(jsonPath("$.readinessLevel").value(ReadinessLevel.STRONG.name()))
                .andExpect(jsonPath("$.requiresHumanReview").value(false))
                .andExpect(jsonPath("$.disclaimer").value(ResultResponse.DISCLAIMER));
    }

    @Test
    @DisplayName("an objective-only interview normalises the objective weight to 100")
    void absentSectionsRedistributeWeight() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.objective.selected").value(true))
                .andExpect(jsonPath("$.objective.normalizedWeight").value(100.00))
                .andExpect(jsonPath("$.coding.selected").value(false))
                .andExpect(jsonPath("$.coding.normalizedWeight").value(0.00))
                .andExpect(jsonPath("$.behavioral.selected").value(false));
    }

    @Test
    @DisplayName("every wrong answer scores zero without going negative")
    void wrongAnswersFloorAtZero() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, false);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallPercentage").value(0.00))
                .andExpect(jsonPath("$.readinessLevel").value(ReadinessLevel.NOT_READY.name()))
                .andExpect(jsonPath("$.improvementAreas").isNotEmpty());
    }

    @Test
    @DisplayName("the shown calculation steps reproduce the reported overall score")
    void calculationStepsAreShown() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        JsonNode body = resultOf(sessionId, candidate);
        assertThat(body.get("calculation")).isNotEmpty();

        BigDecimal weighted = BigDecimal.ZERO;
        for (JsonNode section :
                List.of(body.get("objective"), body.get("coding"), body.get("behavioral"))) {
            weighted = weighted.add(section.get("weightedContribution").decimalValue());
        }
        assertThat(weighted)
                .describedAs("weighted contributions must add up to the headline percentage")
                .isEqualByComparingTo(body.get("overallPercentage").decimalValue());
    }

    @Test
    @DisplayName("skill and difficulty breakdowns are produced")
    void breakdownsArePresent() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillScores[0].skillName").value("Java"))
                .andExpect(jsonPath("$.skillScores[0].percentage").value(100.00))
                .andExpect(jsonPath("$.difficultyScores").isNotEmpty());
    }

    @Test
    @DisplayName("reading a result twice does not change it")
    void computationIsIdempotent() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        JsonNode first = resultOf(sessionId, candidate);
        JsonNode second = resultOf(sessionId, candidate);

        assertThat(second.get("resultId").asText()).isEqualTo(first.get("resultId").asText());
        assertThat(second.get("overallPercentage").decimalValue())
                .isEqualByComparingTo(first.get("overallPercentage").decimalValue());
    }

    // --- behavioral marking ------------------------------------------------

    @Test
    @DisplayName("an unmarked behavioral answer flags the result for human review")
    void unmarkedBehavioralRequiresReview() throws Exception {
        UUID sessionId = behavioralSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresHumanReview").value(true))
                .andExpect(jsonPath("$.behavioral.selected").value(true))
                .andExpect(jsonPath("$.behavioral.percentage").value(0.00));
    }

    @Test
    @DisplayName("marking against the rubric and recomputing raises the behavioral score")
    void rubricMarkingChangesTheScore() throws Exception {
        UUID sessionId = behavioralSession();
        answerAll(sessionId, true);
        submit(sessionId);
        resultOf(sessionId, candidate);

        for (UUID answerId : answerIds(sessionId)) {
            mockMvc.perform(
                            put("/api/v1/answers/" + answerId + "/rubric-scores")
                                    .with(as(admin))
                                    .contentType("application/json")
                                    .content(
                                            json(
                                                    new RubricScoreRequest(
                                                            rubric.getId(),
                                                            new BigDecimal("5.00"),
                                                            "Gave a complete STAR answer with metrics.",
                                                            "Clear ownership throughout."))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.score").value(5.00))
                    .andExpect(jsonPath("$.reviewed").value(true));
        }

        mockMvc.perform(post(resultPath(sessionId) + "/recompute").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.behavioral.percentage").value(100.00))
                .andExpect(jsonPath("$.overallPercentage").value(100.00))
                .andExpect(jsonPath("$.requiresHumanReview").value(false));
    }

    @Test
    @DisplayName("a mark above the rubric maximum is rejected")
    void rubricMarkIsBounded() throws Exception {
        UUID sessionId = behavioralSession();
        answerAll(sessionId, true);
        submit(sessionId);

        UUID answerId = answerIds(sessionId).get(0);
        mockMvc.perform(
                        put("/api/v1/answers/" + answerId + "/rubric-scores")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new RubricScoreRequest(
                                                        rubric.getId(),
                                                        new BigDecimal("9.00"),
                                                        "Evidence text that is long enough.",
                                                        null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a candidate cannot mark their own behavioral answer")
    void candidateCannotMarkOwnAnswer() throws Exception {
        UUID sessionId = behavioralSession();
        answerAll(sessionId, true);
        submit(sessionId);

        UUID answerId = answerIds(sessionId).get(0);
        mockMvc.perform(
                        put("/api/v1/answers/" + answerId + "/rubric-scores")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new RubricScoreRequest(
                                                        rubric.getId(),
                                                        new BigDecimal("5.00"),
                                                        "Marking my own homework here.",
                                                        null))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a reviewer outside the session's organisation cannot read or mark the answer")
    void rubricScoresAreScopedToReadableSessions() throws Exception {
        UUID sessionId = behavioralSession();
        answerAll(sessionId, true);
        submit(sessionId);

        User outsider = createUser("results-outsider@example.com", RoleCode.ROLE_RECRUITER);
        UUID answerId = answerIds(sessionId).get(0);

        // 404 rather than 403: a 403 would confirm the answer id exists.
        mockMvc.perform(get("/api/v1/answers/" + answerId + "/rubric-scores").with(as(outsider)))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        put("/api/v1/answers/" + answerId + "/rubric-scores")
                                .with(as(outsider))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new RubricScoreRequest(
                                                        rubric.getId(),
                                                        new BigDecimal("5.00"),
                                                        "Marking a session I cannot see.",
                                                        null))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a candidate cannot force a recomputation")
    void candidateCannotRecompute() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(post(resultPath(sessionId) + "/recompute").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    // --- access control ----------------------------------------------------

    @Test
    @DisplayName("another candidate's result is a 404, not a 403")
    void otherCandidateGetsNotFound() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId)).with(as(otherCandidate)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a result is not available before the interview is submitted")
    void resultBeforeSubmitIsRejected() throws Exception {
        UUID sessionId = objectiveSession();

        mockMvc.perform(get(resultPath(sessionId)).with(as(candidate)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("progress history is private to the candidate and the administrator")
    void progressHistoryIsPrivate() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);
        resultOf(sessionId, candidate);

        mockMvc.perform(
                        get("/api/v1/candidates/" + candidate.getId() + "/progress-history")
                                .with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sessionId").value(sessionId.toString()))
                .andExpect(jsonPath("$[0].overallPercentage").value(100.00));

        mockMvc.perform(
                        get("/api/v1/candidates/" + candidate.getId() + "/progress-history")
                                .with(as(otherCandidate)))
                .andExpect(status().isNotFound());
    }

    // --- exports -----------------------------------------------------------

    @Test
    @DisplayName("the CSV export carries the score derivation and the disclaimer")
    void csvExportIsComplete() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        MvcResult result =
                mockMvc.perform(get(resultPath(sessionId) + "/export.csv").with(as(candidate)))
                        .andExpect(status().isOk())
                        .andExpect(
                                header().string(
                                                "Content-Disposition",
                                                Matchers.containsString(".csv")))
                        .andReturn();

        String csv = result.getResponse().getContentAsString();
        assertThat(csv).contains("Next Round Prep");
        assertThat(csv).contains("Score derivation");
        assertThat(csv).contains("Overall percentage");
        assertThat(csv).contains(ResultResponse.DISCLAIMER);
    }

    @Test
    @DisplayName("the PDF export returns a real PDF")
    void pdfExportIsAPdf() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        MvcResult result =
                mockMvc.perform(get(resultPath(sessionId) + "/export.pdf").with(as(candidate)))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("application/pdf"))
                        .andReturn();

        byte[] pdf = result.getResponse().getContentAsByteArray();
        assertThat(pdf).hasSizeGreaterThan(500);
        assertThat(new String(pdf, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }

    @Test
    @DisplayName("exports obey the same access rules as the dashboard")
    void exportsAreAccessControlled() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, true);
        submit(sessionId);

        mockMvc.perform(get(resultPath(sessionId) + "/export.pdf").with(as(otherCandidate)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(resultPath(sessionId) + "/export.csv").with(as(otherCandidate)))
                .andExpect(status().isNotFound());
    }

    // --- practice suggestions ----------------------------------------------

    @Test
    @DisplayName("practice suggestions never include an answer key or a served question")
    void suggestionsAreSafeAndFresh() throws Exception {
        UUID sessionId = objectiveSession();
        answerAll(sessionId, false);
        submit(sessionId);

        JsonNode body = resultOf(sessionId, candidate);
        List<String> served = servedQuestionRefs(sessionId);

        for (JsonNode suggestion : body.get("suggestedPractice")) {
            assertThat(suggestion.has("options")).isFalse();
            assertThat(suggestion.has("correctAnswer")).isFalse();
            assertThat(served).doesNotContain(suggestion.get("publicRef").asText());
        }
    }

    // --- rubric catalogue ---------------------------------------------------

    @Test
    @DisplayName("the rubric catalogue is reviewer-only")
    void rubricCatalogueIsReviewerOnly() throws Exception {
        mockMvc.perform(get("/api/v1/rubrics").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("STAR"))
                .andExpect(jsonPath("$[0].maxScore").value(5.00));

        mockMvc.perform(get("/api/v1/rubrics").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    // -----------------------------------------------------------------------
    // Fixture helpers
    // -----------------------------------------------------------------------

    private String resultPath(UUID sessionId) {
        return "/api/v1/sessions/" + sessionId + "/result";
    }

    private JsonNode resultOf(UUID sessionId, User user) throws Exception {
        MvcResult result =
                mockMvc.perform(get(resultPath(sessionId)).with(as(user)))
                        .andExpect(status().isOk())
                        .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private UUID objectiveSession() throws Exception {
        return createSession(List.of(SectionType.OBJECTIVE));
    }

    /**
     * A behavioral-only interview.
     *
     * <p>Seeded lazily so the objective tests are not slowed by question rows
     * they never serve.
     */
    private UUID behavioralSession() throws Exception {
        for (int i = 0; i < 6; i++) {
            Question question =
                    baseQuestion(
                            "Describe a time you resolved a conflict, case " + i,
                            QuestionType.BEHAVIORAL);
            question.setMaxScore(new BigDecimal("10.00"));
            question = questionRepository.save(question);
            questionRubricRepository.save(
                    new QuestionBehavioralRubric(question, rubric, BigDecimal.ONE));
        }
        return createSession(List.of(SectionType.BEHAVIORAL));
    }

    private UUID createSession(List<SectionType> sections) throws Exception {
        InterviewConfigRequest request =
                new InterviewConfigRequest(
                        jobRole.getId(),
                        3,
                        0,
                        List.of(java.getId()),
                        20,
                        sections,
                        DifficultyPreference.BALANCED,
                        SessionMode.FULL_INTERVIEW,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        4L);

        MvcResult created =
                mockMvc.perform(
                                post("/api/v1/assessments")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(json(request)))
                        .andExpect(status().isCreated())
                        .andReturn();

        UUID sessionId =
                UUID.fromString(
                        objectMapper
                                .readTree(created.getResponse().getContentAsString())
                                .get("id")
                                .asText());
        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/start").with(as(candidate)))
                .andExpect(status().isOk());
        return sessionId;
    }

    /** Answers every served question, correctly or incorrectly as asked. */
    private void answerAll(UUID sessionId, boolean correctly) throws Exception {
        for (JsonNode served : servedQuestions(sessionId)) {
            UUID assessmentQuestionId =
                    UUID.fromString(served.get("assessmentQuestionId").asText());
            SaveAnswerRequest body;

            JsonNode options = served.get("options");
            if (options != null && options.size() > 0) {
                Question question = questionByRef(served.get("publicRef").asText());
                UUID optionId =
                        question.getOptions().stream()
                                .filter(o -> o.isCorrect() == correctly)
                                .map(QuestionOption::getId)
                                .findFirst()
                                .orElseThrow();
                body = new SaveAnswerRequest(null, null, List.of(optionId), 30, false);
            } else {
                body =
                        new SaveAnswerRequest(
                                correctly
                                        ? "Situation, task, action and a measurable result."
                                        : "No answer.",
                                null,
                                null,
                                30,
                                false);
            }

            mockMvc.perform(
                            put("/api/v1/assessments/"
                                            + sessionId
                                            + "/questions/"
                                            + assessmentQuestionId
                                            + "/answer")
                                    .with(as(candidate))
                                    .contentType("application/json")
                                    .content(json(body)))
                    .andExpect(status().isOk());
        }
    }

    private void submit(UUID sessionId) throws Exception {
        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/submit").with(as(candidate)))
                .andExpect(status().isOk());
    }

    private JsonNode servedQuestions(UUID sessionId) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/assessments/" + sessionId + "/questions")
                                        .with(as(candidate)))
                        .andExpect(status().isOk())
                        .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private List<String> servedQuestionRefs(UUID sessionId) throws Exception {
        List<String> refs = new ArrayList<>();
        for (JsonNode served : servedQuestions(sessionId)) {
            refs.add(served.get("publicRef").asText());
        }
        return refs;
    }

    private List<UUID> answerIds(UUID sessionId) {
        List<UUID> ids =
                answerRepository.findBySessionId(sessionId).stream()
                        .map(CandidateAnswer::getId)
                        .toList();
        assertThat(ids).describedAs("the session must have stored answers").isNotEmpty();
        return ids;
    }

    private Question questionByRef(String publicRef) {
        return questionRepository.findAll().stream()
                .filter(q -> publicRef.equals(q.getPublicRef()))
                .findFirst()
                .orElseThrow();
    }

    private Question baseQuestion(String text, QuestionType type) {
        Question question =
                new Question(
                        "Q-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        text,
                        type,
                        java);
        question.setDifficulty(Difficulty.MEDIUM);
        question.setReviewStatus(ReviewStatus.APPROVED);
        question.setActive(true);
        question.setMaxScore(BigDecimal.ONE);
        question.setMinExperienceMonths(0);
        question.setEstimatedTimeSeconds(60);
        question.setNormalizedText(text.trim().toLowerCase(Locale.ROOT));
        question.setContentHash(UUID.randomUUID().toString());
        return question;
    }

    private Question approvedMcq(String text, Difficulty difficulty) {
        Question question = baseQuestion(text, QuestionType.MCQ_SINGLE);
        question.setDifficulty(difficulty);
        QuestionOption a = new QuestionOption(question, "A", "The right answer", true);
        a.setDisplayOrder(0);
        QuestionOption b = new QuestionOption(question, "B", "A wrong answer", false);
        b.setDisplayOrder(1);
        question.addOption(a);
        question.addOption(b);
        return questionRepository.save(question);
    }
}
