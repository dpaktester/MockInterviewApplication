package com.nextroundprep.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.assessment.dto.InterviewConfigRequest;
import com.nextroundprep.assessment.dto.SaveAnswerRequest;
import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.entity.SessionMode;
import com.nextroundprep.assessment.service.NoQuestionsAvailableException;
import com.nextroundprep.assessment.service.QuestionSelectionEngine;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.coding.entity.ChallengeKind;
import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.coding.entity.CodingChallenge;
import com.nextroundprep.coding.entity.CodingChallengeLanguage;
import com.nextroundprep.coding.repository.CodingChallengeRepository;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Behaviour tests for interview setup, the selection engine and the
 * assessment flow.
 *
 * <p>The properties worth protecting are: a candidate never sees an answer
 * key, a candidate never sees another candidate's interview, a submitted
 * interview cannot be edited, and the engine never silently produces an empty
 * interview.
 */
class AssessmentFlowTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private JobFamilyRepository jobFamilyRepository;
    @Autowired private JobRoleRepository jobRoleRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private CodingChallengeRepository codingChallengeRepository;
    @Autowired private QuestionSelectionEngine selectionEngine;

    private Skill java;
    private Skill sql;
    private JobRole jobRole;
    private User candidate;
    private User otherCandidate;

    @BeforeEach
    void seedFixtures() {
        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        java = skillRepository.save(new Skill(category, "JAVA", "Java"));
        sql = skillRepository.save(new Skill(category, "SQL", "SQL"));

        JobFamily family = jobFamilyRepository.save(new JobFamily("ENG", "Engineering"));
        jobRole = jobRoleRepository.save(new JobRole(family, "BE_ENG", "Backend Engineer"));

        candidate = createUser("flow-candidate@example.com", RoleCode.ROLE_CANDIDATE);
        otherCandidate = createUser("flow-other@example.com", RoleCode.ROLE_CANDIDATE);

        for (int i = 0; i < 12; i++) {
            approvedMcq(java, "Java objective question number " + i, Difficulty.values()[i % 4]);
        }
        for (int i = 0; i < 6; i++) {
            approvedMcq(sql, "SQL objective question number " + i, Difficulty.values()[i % 4]);
        }
    }

    // --- setup wizard -----------------------------------------------------

    @Test
    @DisplayName("an objective-only interview normalises the weight to 100")
    void objectiveOnlyNormalisesWeights() throws Exception {
        mockMvc.perform(
                        post("/api/v1/assessments")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(config(List.of(SectionType.OBJECTIVE), 30))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.objectiveWeight").value(100.00))
                .andExpect(jsonPath("$.codingWeight").value(0.00))
                .andExpect(jsonPath("$.behavioralWeight").value(0.00))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    @DisplayName("neither a resume nor a job description is required")
    void documentsAreOptional() throws Exception {
        InterviewConfigRequest request = config(List.of(SectionType.OBJECTIVE), 30);
        assertThat(request.resumeId()).isNull();
        assertThat(request.jobDescriptionId()).isNull();

        mockMvc.perform(
                        post("/api/v1/assessments")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalQuestions").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("an unknown skill is a 422, not a 500")
    void unknownSkillIsUnprocessable() throws Exception {
        InterviewConfigRequest request =
                new InterviewConfigRequest(
                        jobRole.getId(),
                        3,
                        0,
                        List.of(UUID.randomUUID()),
                        30,
                        List.of(SectionType.OBJECTIVE),
                        DifficultyPreference.BALANCED,
                        SessionMode.FULL_INTERVIEW,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        1L);

        mockMvc.perform(
                        post("/api/v1/assessments")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("UNKNOWN_REFERENCE"));
    }

    @Test
    @DisplayName("selecting no assessment type fails validation")
    void noSectionTypeIsRejected() throws Exception {
        mockMvc.perform(
                        post("/api/v1/assessments")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(config(List.of(), 30))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("an empty bank produces a useful error, never a zero-question interview")
    void emptyBankIsReported() throws Exception {
        questionRepository.deleteAll();

        mockMvc.perform(
                        post("/api/v1/assessments")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(config(List.of(SectionType.OBJECTIVE), 30))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NO_QUESTIONS_AVAILABLE"));
    }

    @Test
    @DisplayName("a question outside the experience window is never served")
    void experienceWindowIsRespected() {
        questionRepository.deleteAll();
        Question senior = approvedMcq(java, "A question only for seniors", Difficulty.HARD);
        senior.setMinExperienceMonths(120);
        questionRepository.save(senior);

        Assertions.assertThatThrownBy(
                        () ->
                                selectionEngine.select(
                                        new QuestionSelectionEngine.Request(
                                                SectionType.OBJECTIVE,
                                                List.of(java.getId()),
                                                12,
                                                DifficultyPreference.BALANCED,
                                                5,
                                                Set.of(),
                                                1L)))
                .isInstanceOf(NoQuestionsAvailableException.class);
    }

    // --- the selection engine --------------------------------------------

    @Test
    @DisplayName("the engine never repeats a question within one section")
    void noDuplicatesWithinASection() {
        QuestionSelectionEngine.Result result =
                selectionEngine.select(
                        new QuestionSelectionEngine.Request(
                                SectionType.OBJECTIVE,
                                List.of(java.getId(), sql.getId()),
                                36,
                                DifficultyPreference.BALANCED,
                                10,
                                Set.of(),
                                42L));

        List<UUID> ids = result.selected().stream().map(Question::getId).toList();
        assertThat(ids).doesNotHaveDuplicates();
        assertThat(ids).hasSize(10);
    }

    @Test
    @DisplayName("a thin bank reports a shortfall rather than failing")
    void thinBankReportsShortfall() {
        QuestionSelectionEngine.Result result =
                selectionEngine.select(
                        new QuestionSelectionEngine.Request(
                                SectionType.OBJECTIVE,
                                List.of(sql.getId()),
                                36,
                                DifficultyPreference.BALANCED,
                                25,
                                Set.of(),
                                42L));

        assertThat(result.shortfall()).isPositive();
        assertThat(result.relaxations()).isNotEmpty();
        assertThat(result.selected()).isNotEmpty();
    }

    @Test
    @DisplayName("excluded questions are not served again")
    void exclusionsAreHonoured() {
        List<UUID> all = questionRepository.findAll().stream().map(Question::getId).toList();
        Set<UUID> excluded = Set.copyOf(all.subList(0, all.size() - 3));

        QuestionSelectionEngine.Result result =
                selectionEngine.select(
                        new QuestionSelectionEngine.Request(
                                SectionType.OBJECTIVE,
                                List.of(java.getId(), sql.getId()),
                                36,
                                DifficultyPreference.BALANCED,
                                10,
                                excluded,
                                42L));

        assertThat(result.selected()).hasSize(3);
        assertThat(result.selected().stream().map(Question::getId))
                .doesNotContainAnyElementsOf(excluded);
    }

    @Test
    @DisplayName("the same seed produces the same interview")
    void selectionIsReproducible() {
        QuestionSelectionEngine.Request request =
                new QuestionSelectionEngine.Request(
                        SectionType.OBJECTIVE,
                        List.of(java.getId(), sql.getId()),
                        36,
                        DifficultyPreference.BALANCED,
                        8,
                        Set.of(),
                        7L);

        assertThat(selectionEngine.select(request).selected().stream().map(Question::getId).toList())
                .isEqualTo(
                        selectionEngine.select(request).selected().stream()
                                .map(Question::getId)
                                .toList());
    }

    @Test
    @DisplayName("adaptive difficulty steps one level at a time and clamps at the ends")
    void adaptiveSteps() {
        assertThat(selectionEngine.nextAdaptiveDifficulty(Difficulty.MEDIUM, true))
                .isEqualTo(Difficulty.HARD);
        assertThat(selectionEngine.nextAdaptiveDifficulty(Difficulty.MEDIUM, false))
                .isEqualTo(Difficulty.EASY);
        assertThat(selectionEngine.nextAdaptiveDifficulty(Difficulty.EASY, false))
                .isEqualTo(Difficulty.EASY);
        assertThat(selectionEngine.nextAdaptiveDifficulty(Difficulty.EXPERT, true))
                .isEqualTo(Difficulty.EXPERT);
    }

    // --- the flow ---------------------------------------------------------

    @Test
    @DisplayName("questions cannot be fetched before the interview is started")
    void questionsRequireAStart() throws Exception {
        UUID sessionId = createSession();

        mockMvc.perform(get("/api/v1/assessments/" + sessionId + "/questions").with(as(candidate)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a served question never carries the answer key")
    void servedQuestionHidesTheKey() throws Exception {
        UUID sessionId = startedSession();

        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/assessments/" + sessionId + "/questions")
                                        .with(as(candidate)))
                        .andExpect(status().isOk())
                        .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("\"correct\"");
        assertThat(body).doesNotContain("expectedAnswer");
        assertThat(body).doesNotContain("explanation");
    }

    @Test
    @DisplayName("a coding question carries the challenge id; an objective one does not")
    void codingQuestionCarriesItsChallengeId() throws Exception {
        CodingChallenge challenge = codingChallenge();

        MvcResult created =
                mockMvc.perform(
                                post("/api/v1/assessments")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(
                                                json(
                                                        config(
                                                                List.of(
                                                                        SectionType.OBJECTIVE,
                                                                        SectionType.CODING),
                                                                45))))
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

        List<JsonNode> served = allQuestions(sessionId);
        List<JsonNode> coding =
                served.stream()
                        .filter(q -> "CODING_CHALLENGE".equals(q.get("questionType").asText()))
                        .toList();

        assertThat(coding).isNotEmpty();
        assertThat(coding)
                .allSatisfy(
                        q ->
                                assertThat(q.get("codingChallengeId").asText())
                                        .isEqualTo(challenge.getId().toString()));
        assertThat(served.stream().filter(q -> !coding.contains(q)))
                .allSatisfy(q -> assertThat(q.hasNonNull("codingChallengeId")).isFalse());
    }

    @Test
    @DisplayName("another candidate's interview reports as missing, not forbidden")
    void othersInterviewIsNotEnumerable() throws Exception {
        UUID sessionId = createSession();

        mockMvc.perform(get("/api/v1/assessments/" + sessionId).with(as(otherCandidate)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an answer autosaves and is returned on the next read")
    void answerAutosavesAndResumes() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());
        UUID optionId = UUID.fromString(first.get("options").get(0).get("id").asText());

        mockMvc.perform(
                        put("/api/v1/assessments/"
                                        + sessionId
                                        + "/questions/"
                                        + questionId
                                        + "/answer")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new SaveAnswerRequest(
                                                        null, null, List.of(optionId), 42, false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANSWERED"))
                .andExpect(jsonPath("$.savedAnswer.timeSpentSeconds").value(42));

        mockMvc.perform(
                        get("/api/v1/assessments/" + sessionId + "/questions/" + questionId)
                                .with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.savedAnswer.selectedOptionIds[0]").value(optionId.toString()));
    }

    @Test
    @DisplayName("an option from a different question is rejected")
    void foreignOptionIsRejected() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());

        mockMvc.perform(
                        put("/api/v1/assessments/"
                                        + sessionId
                                        + "/questions/"
                                        + questionId
                                        + "/answer")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new SaveAnswerRequest(
                                                        null,
                                                        null,
                                                        List.of(UUID.randomUUID()),
                                                        10,
                                                        false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("a single-choice question refuses two selections")
    void singleChoiceRefusesTwoSelections() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());
        UUID a = UUID.fromString(first.get("options").get(0).get("id").asText());
        UUID b = UUID.fromString(first.get("options").get(1).get("id").asText());

        mockMvc.perform(
                        put("/api/v1/assessments/"
                                        + sessionId
                                        + "/questions/"
                                        + questionId
                                        + "/answer")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(new SaveAnswerRequest(null, null, List.of(a, b), 5, false))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("the review grid reports what has been attempted")
    void reviewGridReportsProgress() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());
        UUID optionId = UUID.fromString(first.get("options").get(0).get("id").asText());
        answer(sessionId, questionId, optionId);

        mockMvc.perform(get("/api/v1/assessments/" + sessionId + "/review").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].attempted").value(true))
                .andExpect(jsonPath("$[0].status").value("ANSWERED"));
    }

    @Test
    @DisplayName("submitting scores the objective answers and closes the interview")
    void submitScoresObjectiveAnswers() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());
        UUID correctOption = UUID.fromString(first.get("options").get(0).get("id").asText());
        answer(sessionId, questionId, correctOption);

        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/submit").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.submittedAt").exists());
    }

    @Test
    @DisplayName("a submitted interview cannot be answered or submitted again")
    void submittedInterviewIsClosed() throws Exception {
        UUID sessionId = startedSession();
        JsonNode first = firstQuestion(sessionId);
        UUID questionId = UUID.fromString(first.get("assessmentQuestionId").asText());

        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/submit").with(as(candidate)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/submit").with(as(candidate)))
                .andExpect(status().isConflict());

        mockMvc.perform(
                        put("/api/v1/assessments/"
                                        + sessionId
                                        + "/questions/"
                                        + questionId
                                        + "/answer")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(new SaveAnswerRequest("too late", null, null, 1, false))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("the next-question endpoint returns 204 once everything is answered")
    void nextReturnsNoContentWhenFinished() throws Exception {
        UUID sessionId = startedSession();
        for (JsonNode question : allQuestions(sessionId)) {
            UUID questionId = UUID.fromString(question.get("assessmentQuestionId").asText());
            UUID optionId = UUID.fromString(question.get("options").get(0).get("id").asText());
            answer(sessionId, questionId, optionId);
        }

        mockMvc.perform(
                        get("/api/v1/assessments/" + sessionId + "/questions/next")
                                .with(as(candidate)))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("a candidate only ever lists their own interviews")
    void listIsScopedToTheOwner() throws Exception {
        createSession();

        mockMvc.perform(get("/api/v1/assessments").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/assessments").with(as(otherCandidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // --- helpers ----------------------------------------------------------

    private InterviewConfigRequest config(List<SectionType> sections, int minutes) {
        return new InterviewConfigRequest(
                jobRole.getId(),
                3,
                0,
                List.of(java.getId(), sql.getId()),
                minutes,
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
                11L);
    }

    private UUID createSession() throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/assessments")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(json(config(List.of(SectionType.OBJECTIVE), 15))))
                        .andExpect(status().isCreated())
                        .andReturn();
        return UUID.fromString(
                objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID startedSession() throws Exception {
        UUID sessionId = createSession();
        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/start").with(as(candidate)))
                .andExpect(status().isOk());
        return sessionId;
    }

    private List<JsonNode> allQuestions(UUID sessionId) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/assessments/" + sessionId + "/questions")
                                        .with(as(candidate)))
                        .andExpect(status().isOk())
                        .andReturn();
        List<JsonNode> nodes = new ArrayList<>();
        objectMapper.readTree(result.getResponse().getContentAsString()).forEach(nodes::add);
        return nodes;
    }

    private JsonNode firstQuestion(UUID sessionId) throws Exception {
        return allQuestions(sessionId).get(0);
    }

    private void answer(UUID sessionId, UUID questionId, UUID optionId) throws Exception {
        mockMvc.perform(
                        put("/api/v1/assessments/"
                                        + sessionId
                                        + "/questions/"
                                        + questionId
                                        + "/answer")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new SaveAnswerRequest(
                                                        null, null, List.of(optionId), 20, false))))
                .andExpect(status().isOk());
    }

    /** An approved, servable coding question with its challenge attached. */
    private CodingChallenge codingChallenge() {
        Question question =
                new Question(
                        "Q-CODE-SERVED",
                        "Reverse a linked list in place",
                        QuestionType.CODING_CHALLENGE,
                        java);
        question.setDifficulty(Difficulty.MEDIUM);
        question.setReviewStatus(ReviewStatus.APPROVED);
        question.setActive(true);
        question.setMaxScore(BigDecimal.TEN);
        question.setMinExperienceMonths(0);
        question.setEstimatedTimeSeconds(900);
        question.setNormalizedText("reverse a linked list in place");
        question.setContentHash(UUID.randomUUID().toString());
        questionRepository.save(question);

        CodingChallenge challenge =
                new CodingChallenge(question, "Reverse the list without allocating a new one.");
        challenge.setChallengeKind(ChallengeKind.ALGORITHM);
        challenge.setTimeLimitMs(30_000);
        challenge.setMemoryLimitMb(256);
        CodingChallengeLanguage language =
                new CodingChallengeLanguage(challenge, CodeLanguage.JAVA, "class Main { }");
        language.setEnabled(true);
        challenge.addLanguage(language);
        return codingChallengeRepository.save(challenge);
    }

    /** An approved, servable MCQ with option A as the correct answer. */
    private Question approvedMcq(Skill skill, String text, Difficulty difficulty) {
        Question question =
                new Question(
                        "Q-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        text,
                        QuestionType.MCQ_SINGLE,
                        skill);
        question.setDifficulty(difficulty);
        question.setReviewStatus(ReviewStatus.APPROVED);
        question.setActive(true);
        question.setMaxScore(BigDecimal.ONE);
        question.setMinExperienceMonths(0);
        question.setEstimatedTimeSeconds(60);
        question.setNormalizedText(text.trim().toLowerCase(Locale.ROOT));
        question.setContentHash(UUID.randomUUID().toString());
        QuestionOption a = new QuestionOption(question, "A", "The right answer", true);
        a.setDisplayOrder(0);
        QuestionOption b = new QuestionOption(question, "B", "A wrong answer", false);
        b.setDisplayOrder(1);
        question.addOption(a);
        question.addOption(b);
        return questionRepository.save(question);
    }
}
