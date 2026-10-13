package com.nextroundprep.coding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.coding.dto.CodeRunRequest;
import com.nextroundprep.coding.entity.ChallengeKind;
import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.coding.entity.CodingChallenge;
import com.nextroundprep.coding.entity.CodingChallengeLanguage;
import com.nextroundprep.coding.entity.CodingTestCase;
import com.nextroundprep.coding.entity.ExecutionStatus;
import com.nextroundprep.coding.entity.ReferenceSolution;
import com.nextroundprep.coding.entity.TestCaseVisibility;
import com.nextroundprep.coding.repository.CodingChallengeRepository;
import com.nextroundprep.coding.repository.ReferenceSolutionRepository;
import com.nextroundprep.coding.runner.CodeRunner;
import com.nextroundprep.coding.runner.DisabledCodeRunner;
import com.nextroundprep.coding.runner.ExecutionOutcome;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.support.StubCodeRunner;
import com.nextroundprep.support.StubCodeRunnerConfiguration;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Behaviour tests for the online IDE: the answer-key boundary, Run vs
 * Submit, partial credit, and the fail-closed runner.
 *
 * <p>No candidate code is actually executed here — {@link StubCodeRunner}
 * stands in for the sandbox, which is exactly the point: the application must
 * never contain a code path that runs candidate source itself.
 */
@Import(StubCodeRunnerConfiguration.class)
class CodingFlowTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private CodingChallengeRepository challengeRepository;
    @Autowired private ReferenceSolutionRepository referenceSolutionRepository;
    @Autowired private CodeRunner codeRunner;

    private StubCodeRunner runner;
    private CodingChallenge challenge;
    private User candidate;
    private User otherCandidate;

    @BeforeEach
    void seedFixtures() {
        runner = (StubCodeRunner) codeRunner;
        runner.reset();

        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        Skill java = skillRepository.save(new Skill(category, "JAVA", "Java"));

        candidate = createUser("coding-candidate@example.com", RoleCode.ROLE_CANDIDATE);
        otherCandidate = createUser("coding-other@example.com", RoleCode.ROLE_CANDIDATE);

        challenge = challenge(java);
    }

    // --- answer-key boundary ---------------------------------------------

    @Test
    @DisplayName("the challenge view exposes public samples but never hidden cases")
    void challengeHidesHiddenCases() throws Exception {
        MvcResult result =
                mockMvc.perform(get("/api/v1/coding/challenges/" + challenge.getId()).with(as(candidate)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.publicTestCases.length()").value(1))
                        .andExpect(jsonPath("$.publicTestCases[0].name").value("sample"))
                        .andExpect(jsonPath("$.hiddenTestCount").value(3))
                        .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("hidden-input");
        assertThat(body).doesNotContain("hidden-expected");
        assertThat(body).doesNotContain("Use a hash map");
        assertThat(body).doesNotContain("class Solution");
    }

    @Test
    @DisplayName("the challenge response has no field that could carry the answer key")
    void challengeResponseHasNoAnswerKeyFields() throws Exception {
        MvcResult result =
                mockMvc.perform(get("/api/v1/coding/challenges/" + challenge.getId()).with(as(candidate)))
                        .andExpect(status().isOk())
                        .andReturn();
        String body = result.getResponse().getContentAsString().toLowerCase(Locale.ROOT);
        assertThat(body).doesNotContain("expectedapproach");
        assertThat(body).doesNotContain("evaluationrules");
        assertThat(body).doesNotContain("referencesolution");
        assertThat(body).doesNotContain("sourcecode");
    }

    @Test
    @DisplayName("a submission reports hidden cases as counts only")
    void submissionHidesHiddenResults() throws Exception {
        runner.echoStdin();

        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(json(request("print(input())"))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalTests").value(4))
                        .andExpect(jsonPath("$.hiddenTestCount").value(3))
                        .andExpect(jsonPath("$.results.length()").value(1))
                        .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("hidden-input");
        assertThat(body).doesNotContain("hidden-case");
    }

    // --- run vs submit ----------------------------------------------------

    @Test
    @DisplayName("Run executes public cases only and never scores")
    void runUsesPublicCasesOnly() throws Exception {
        runner.echoStdin();

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(input())"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("RUN"))
                .andExpect(jsonPath("$.totalTests").value(1))
                .andExpect(jsonPath("$.hiddenTestCount").value(0))
                .andExpect(jsonPath("$.score").doesNotExist());

        assertThat(runner.executionCount()).isEqualTo(1);
        assertThat(runner.requests().get(0).stdin()).isEqualTo("sample-input");
    }

    @Test
    @DisplayName("Submit executes every case, public and hidden")
    void submitUsesAllCases() throws Exception {
        runner.echoStdin();

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(input())"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("SUBMIT"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalTests").value(4))
                .andExpect(jsonPath("$.passedTests").value(4))
                .andExpect(jsonPath("$.hiddenTestsPassed").value(3));

        assertThat(runner.executionCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("a wrong answer fails every case without erroring")
    void wrongAnswerFailsCleanly() throws Exception {
        runner.alwaysOutput("definitely wrong");

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print('definitely wrong')"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.passedTests").value(0))
                .andExpect(jsonPath("$.hiddenTestsPassed").value(0));
    }

    @Test
    @DisplayName("partial credit follows the weighted pass rate")
    void partialCreditIsWeighted() throws Exception {
        // Passes only the public sample: 1 of 4 equally weighted cases.
        runner.respondWith(
                request ->
                        "sample-input".equals(request.stdin())
                                ? ExecutionOutcome.ok("sample-input", null, 0, 2, 512)
                                : ExecutionOutcome.ok("nope", null, 0, 2, 512));

        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(json(request("partial"))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.passedTests").value(1))
                        .andExpect(jsonPath("$.totalTests").value(4))
                        .andReturn();

        // Without an assessment question there is no max score to scale, so
        // the pass rate is reported through the counters rather than a score.
        JsonNode score =
                objectMapper.readTree(result.getResponse().getContentAsString()).get("score");
        assertThat(score == null || score.isNull()).isTrue();
    }

    @Test
    @DisplayName("a compile error stops execution and marks the rest skipped")
    void compileErrorShortCircuits() throws Exception {
        runner.failToCompile("error: ';' expected");

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("not valid java"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPILE_ERROR"))
                .andExpect(jsonPath("$.passedTests").value(0))
                .andExpect(jsonPath("$.compileOutput").value("error: ';' expected"));

        // Only the first case was dispatched; the remaining three were skipped.
        assertThat(runner.executionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("a runner failure mid-flight is recorded, not thrown away")
    void runnerFailureIsRecorded() throws Exception {
        runner.alwaysFail(ExecutionStatus.INTERNAL_ERROR, "sandbox exploded");

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/submit")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("whatever"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNER_UNAVAILABLE"))
                .andExpect(jsonPath("$.passedTests").value(0));
    }

    // --- validation and fail-closed behaviour -----------------------------

    @Test
    @DisplayName("a language the challenge does not offer is rejected")
    void unsupportedChallengeLanguageRejected() throws Exception {
        CodeRunRequest request = new CodeRunRequest("RUBY", "puts 1", null, null);

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("an unknown language name is rejected rather than guessed")
    void unknownLanguageRejected() throws Exception {
        CodeRunRequest request = new CodeRunRequest("BRAINFUCK", "+++", null, null);

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a language the runner cannot execute is rejected before dispatch")
    void runnerUnsupportedLanguageRejected() throws Exception {
        runner.setSupported(EnumSet.of(CodeLanguage.PYTHON));

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(new CodeRunRequest("JAVA", "class A {}", null, null))))
                .andExpect(status().isBadRequest());

        assertThat(runner.executionCount()).isZero();
    }

    @Test
    @DisplayName("an unavailable runner refuses with RUNNER_NOT_CONFIGURED and runs nothing")
    void unavailableRunnerFailsClosed() throws Exception {
        runner.setAvailable(false);

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(1)"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("RUNNER_NOT_CONFIGURED"));

        assertThat(runner.executionCount()).isZero();
    }

    @Test
    @DisplayName("the challenge view advertises that execution is unavailable")
    void challengeReportsExecutionUnavailable() throws Exception {
        runner.setAvailable(false);

        mockMvc.perform(get("/api/v1/coding/challenges/" + challenge.getId()).with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executionAvailable").value(false))
                .andExpect(jsonPath("$.executionUnavailableReason").isNotEmpty());
    }

    @Test
    @DisplayName("the default runner refuses to execute anything")
    void defaultRunnerIsDisabled() {
        DisabledCodeRunner disabled = new DisabledCodeRunner();

        assertThat(disabled.isAvailable()).isFalse();
        assertThat(disabled.supportedLanguages()).isEmpty();
        assertThat(disabled.execute(null).status()).isEqualTo(ExecutionStatus.INTERNAL_ERROR);
    }

    @Test
    @DisplayName("source code beyond the configured limit is refused with 413")
    void oversizeSourceRejected() throws Exception {
        String huge = "x".repeat(70_000);

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request(huge))))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error").value("PAYLOAD_TOO_LARGE"));

        assertThat(runner.executionCount()).isZero();
    }

    @Test
    @DisplayName("an unknown challenge is a 404")
    void unknownChallengeIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/coding/challenges/" + UUID.randomUUID()).with(as(candidate)))
                .andExpect(status().isNotFound());
    }

    // --- ownership --------------------------------------------------------

    @Test
    @DisplayName("another candidate's submission is a 404, not a 403")
    void otherCandidateSubmissionIsNotFound() throws Exception {
        runner.echoStdin();

        MvcResult created =
                mockMvc.perform(
                                post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(json(request("print(input())"))))
                        .andExpect(status().isOk())
                        .andReturn();
        String submissionId =
                objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(
                        get("/api/v1/coding/submissions/" + submissionId).with(as(otherCandidate)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/coding/submissions/" + submissionId).with(as(candidate)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("submission history is scoped to the caller")
    void historyIsScopedToCaller() throws Exception {
        runner.echoStdin();
        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(input())"))))
                .andExpect(status().isOk());

        mockMvc.perform(
                        get("/api/v1/coding/challenges/" + challenge.getId() + "/submissions")
                                .with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(
                        get("/api/v1/coding/challenges/" + challenge.getId() + "/submissions")
                                .with(as(otherCandidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("an anonymous caller cannot execute code")
    void anonymousCannotExecute() throws Exception {
        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .contentType("application/json")
                                .content(json(request("print(1)"))))
                .andExpect(status().isUnauthorized());
    }

    // --- limits -----------------------------------------------------------

    @Test
    @DisplayName("the requested CPU limit never exceeds the deployment ceiling")
    void cpuLimitIsCappedByConfiguration() throws Exception {
        runner.echoStdin();

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(input())"))))
                .andExpect(status().isOk());

        // The challenge asks for 30s; configuration caps it at 5s.
        assertThat(runner.requests().get(0).cpuTimeLimitSeconds()).isLessThanOrEqualTo(5);
    }

    @Test
    @DisplayName("network access is never requested for the sandbox")
    void networkIsNeverRequested() throws Exception {
        runner.echoStdin();

        mockMvc.perform(
                        post("/api/v1/coding/challenges/" + challenge.getId() + "/run")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(request("print(input())"))))
                .andExpect(status().isOk());

        assertThat(runner.requests().get(0).enableNetwork()).isFalse();
    }

    // --- fixtures ---------------------------------------------------------

    private CodeRunRequest request(String sourceCode) {
        return new CodeRunRequest("JAVA", sourceCode, null, null);
    }

    /**
     * A challenge with one public sample and three hidden cases, plus answer
     * key material that must never surface.
     */
    private CodingChallenge challenge(Skill skill) {
        Question question =
                new Question(
                        "Q-CODE-1",
                        "Echo the input back",
                        QuestionType.CODING_CHALLENGE,
                        skill);
        question.setDifficulty(Difficulty.MEDIUM);
        question.setReviewStatus(ReviewStatus.APPROVED);
        question.setActive(true);
        question.setMaxScore(BigDecimal.TEN);
        question.setMinExperienceMonths(0);
        question.setEstimatedTimeSeconds(900);
        question.setNormalizedText("echo the input back");
        question.setContentHash(UUID.randomUUID().toString());
        questionRepository.save(question);

        CodingChallenge created =
                new CodingChallenge(question, "Read a line from stdin and print it back.");
        created.setChallengeKind(ChallengeKind.ALGORITHM);
        created.setTimeLimitMs(30_000);
        created.setMemoryLimitMb(256);
        created.setExpectedApproach("Use a hash map and a single pass.");
        created.setEvaluationRulesJson("{\"style\":\"strict\"}");

        CodingChallengeLanguage java =
                new CodingChallengeLanguage(created, CodeLanguage.JAVA, "class Main { }");
        java.setDisplayOrder(0);
        created.addLanguage(java);
        CodingChallengeLanguage python =
                new CodingChallengeLanguage(created, CodeLanguage.PYTHON, "print(input())");
        python.setDisplayOrder(1);
        created.addLanguage(python);

        CodingTestCase sample =
                new CodingTestCase(
                        created,
                        "sample",
                        "sample-input",
                        "sample-input",
                        TestCaseVisibility.PUBLIC);
        sample.setDisplayOrder(0);
        created.addTestCase(sample);
        for (int i = 0; i < 3; i++) {
            CodingTestCase hidden =
                    new CodingTestCase(
                            created,
                            "hidden-case-" + i,
                            "hidden-input-" + i,
                            "hidden-input-" + i,
                            TestCaseVisibility.HIDDEN);
            hidden.setDisplayOrder(i + 1);
            created.addTestCase(hidden);
        }

        created.getLanguages().forEach(language -> language.setEnabled(true));
        CodingChallenge saved = challengeRepository.save(created);

        referenceSolutionRepository.save(
                new ReferenceSolution(
                        saved, CodeLanguage.JAVA, "class Solution { /* answer */ }"));
        return saved;
    }
}
