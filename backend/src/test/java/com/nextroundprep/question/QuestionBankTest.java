package com.nextroundprep.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.question.dto.QuestionOptionRequest;
import com.nextroundprep.question.dto.QuestionRequest;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Behaviour tests for the question bank.
 *
 * <p>The two rules worth protecting with tests are the authoring rule — only
 * candidates and administrators may write questions — and the answer-key rule:
 * nothing a candidate can call may disclose the correct option.
 */
class QuestionBankTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private QuestionRepository questionRepository;

    private Skill skill;
    private User admin;
    private User candidate;
    private User recruiter;

    @BeforeEach
    void seedFixtures() {
        SkillCategory category = skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        skill = skillRepository.save(new Skill(category, "JAVA", "Java"));
        admin = createUser("qb-admin@example.com", RoleCode.ROLE_ADMIN);
        candidate = createUser("qb-candidate@example.com", RoleCode.ROLE_CANDIDATE);
        recruiter = createUser("qb-recruiter@example.com", RoleCode.ROLE_RECRUITER);
    }

    // --- the authoring rule ----------------------------------------------

    @Test
    @DisplayName("a recruiter may not author questions")
    void recruiterCannotAuthor() throws Exception {
        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(recruiter))
                                .contentType("application/json")
                                .content(json(mcq("What does JVM stand for in this context?"))))
                .andExpect(status().isForbidden());

        assertThat(questionRepository.count()).isZero();
    }

    @Test
    @DisplayName("a candidate may author, but the question lands in draft and not live")
    void candidateAuthorsADraft() throws Exception {
        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(mcq("Which collection preserves insertion order?"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publicRef").exists());
    }

    @Test
    @DisplayName("an administrator's question is approved on creation")
    void adminPublishesDirectly() throws Exception {
        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(json(mcq("Which keyword prevents subclassing?"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("a candidate cannot approve their own question")
    void candidateCannotSelfApprove() throws Exception {
        UUID id = createAs(candidate, mcq("Why is String immutable in Java?"));

        mockMvc.perform(post("/api/v1/questions/" + id + "/submit").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/v1/admin/questions/" + id + "/approve").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an administrator approves a submitted question and it becomes servable")
    void adminApprovesSubmittedQuestion() throws Exception {
        UUID id = createAs(candidate, mcq("What is the default initial HashMap capacity?"));
        mockMvc.perform(post("/api/v1/questions/" + id + "/submit").with(as(candidate)))
                .andExpect(status().isOk());

        mockMvc.perform(
                        post("/api/v1/admin/questions/" + id + "/approve")
                                .with(as(admin))
                                .contentType("application/json")
                                .content("{\"comments\":\"Looks right\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mockMvc.perform(get("/api/v1/questions/" + id + "/candidate-view").with(as(candidate)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a rejection without a reason is refused")
    void rejectionNeedsAReason() throws Exception {
        UUID id = createAs(candidate, mcq("Describe the Java memory model briefly."));

        mockMvc.perform(
                        post("/api/v1/admin/questions/" + id + "/reject")
                                .with(as(admin))
                                .contentType("application/json")
                                .content("{\"comments\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    // --- the answer-key rule ----------------------------------------------

    @Test
    @DisplayName("the candidate view never reveals which option is correct")
    void candidateViewHidesTheAnswerKey() throws Exception {
        UUID id = createAs(admin, mcq("Which structure gives O(1) average lookup?"));

        MvcResult result =
                mockMvc.perform(get("/api/v1/questions/" + id + "/candidate-view").with(as(candidate)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.options.length()").value(3))
                        .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("correct");
        assertThat(body).doesNotContain("expectedAnswer");
        assertThat(body).doesNotContain("rubricJson");
    }

    @Test
    @DisplayName("a candidate cannot read another author's question in full")
    void candidateCannotReadSomeoneElsesQuestion() throws Exception {
        UUID id = createAs(admin, mcq("Which annotation marks a Spring bean factory?"));

        mockMvc.perform(get("/api/v1/questions/" + id).with(as(candidate)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an unapproved question is invisible through the candidate view")
    void unapprovedQuestionIsNotServable() throws Exception {
        UUID id = createAs(candidate, mcq("Which loop construct iterates an Iterable?"));

        mockMvc.perform(get("/api/v1/questions/" + id + "/candidate-view").with(as(candidate)))
                .andExpect(status().isNotFound());
    }

    // --- validation and duplicates ----------------------------------------

    @Test
    @DisplayName("an equivalent question in the same skill is rejected as a duplicate")
    void duplicateIsRejected() throws Exception {
        createAs(admin, mcq("Which collection type forbids duplicate elements?"));

        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(json(mcq("which  collection TYPE forbids duplicate elements"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_QUESTION"));
    }

    @Test
    @DisplayName("a single-answer question may not have two correct options")
    void singleChoiceRejectsTwoCorrectOptions() throws Exception {
        QuestionRequest request =
                base(
                        "Which of these are JVM languages, pick one?",
                        QuestionType.MCQ_SINGLE,
                        List.of(
                                new QuestionOptionRequest("A", "Java", true, null, 0),
                                new QuestionOptionRequest("B", "Kotlin", true, null, 1)));

        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a free-text question needs an expected answer or a rubric")
    void freeTextNeedsGradingGuidance() throws Exception {
        QuestionRequest request =
                new QuestionRequest(
                        "Explain the difference between a process and a thread.",
                        QuestionType.LONG_FORM,
                        skill.getId(),
                        null,
                        null,
                        null,
                        0,
                        null,
                        null,
                        Difficulty.MEDIUM,
                        null,
                        null,
                        null,
                        BigDecimal.TEN,
                        BigDecimal.ONE,
                        300,
                        null,
                        false,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of());

        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a question referencing an unknown skill is an unknown reference, not a 404")
    void unknownSkillIsUnprocessable() throws Exception {
        QuestionRequest request =
                new QuestionRequest(
                        "Which HTTP status means unprocessable content?",
                        QuestionType.MCQ_SINGLE,
                        UUID.randomUUID(),
                        null,
                        null,
                        null,
                        0,
                        null,
                        null,
                        Difficulty.EASY,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        false,
                        List.of(
                                new QuestionOptionRequest("A", "422", true, null, 0),
                                new QuestionOptionRequest("B", "404", false, null, 1)),
                        List.of(),
                        List.of(),
                        List.of());

        mockMvc.perform(
                        post("/api/v1/questions")
                                .with(as(admin))
                                .contentType("application/json")
                                .content(json(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("UNKNOWN_REFERENCE"));
    }

    @Test
    @DisplayName("an author cannot edit their question once it is approved")
    void approvedQuestionIsNoLongerAuthorEditable() throws Exception {
        UUID id = createAs(candidate, mcq("What does the volatile keyword guarantee?"));
        mockMvc.perform(post("/api/v1/questions/" + id + "/submit").with(as(candidate)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/questions/" + id + "/approve").with(as(admin)))
                .andExpect(status().isOk());

        mockMvc.perform(
                        put("/api/v1/questions/" + id)
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(mcq("What exactly does volatile guarantee in Java?"))))
                .andExpect(status().isConflict());
    }

    // --- bulk import ------------------------------------------------------

    @Test
    @DisplayName("a CSV dry run reports what would happen and writes nothing")
    void csvDryRunWritesNothing() throws Exception {
        String csv =
                """
                questionText,questionType,skillCode,difficulty,optionA,optionB,correctOptions
                Which keyword declares a constant reference in Java?,MCQ_SINGLE,JAVA,EASY,final,static,A
                Which interface does a for-each loop require?,MCQ_SINGLE,JAVA,EASY,Iterable,Cloneable,A
                """;

        mockMvc.perform(
                        multipart("/api/v1/admin/questions/import")
                                .file(csvFile(csv))
                                .param("dryRun", "true")
                                .with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.importedCount").value(2))
                .andExpect(jsonPath("$.failedCount").value(0));

        assertThat(questionRepository.count()).isZero();
    }

    @Test
    @DisplayName("a real CSV import stores the good rows and reports the bad ones")
    void csvImportReportsPerRowErrors() throws Exception {
        String csv =
                """
                questionText,questionType,skillCode,difficulty,optionA,optionB,correctOptions
                Which keyword declares a constant reference in Java?,MCQ_SINGLE,JAVA,EASY,final,static,A
                Which package holds the collections framework?,MCQ_SINGLE,NO_SUCH_SKILL,EASY,java.util,java.io,A
                """;

        mockMvc.perform(
                        multipart("/api/v1/admin/questions/import").file(csvFile(csv)).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.failedCount").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED_WITH_ERRORS"));

        assertThat(questionRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("a recruiter may not import questions either")
    void recruiterCannotImport() throws Exception {
        String csv =
                """
                questionText,questionType,skillCode,difficulty,optionA,optionB,correctOptions
                Which keyword declares a constant reference in Java?,MCQ_SINGLE,JAVA,EASY,final,static,A
                """;

        mockMvc.perform(
                        multipart("/api/v1/admin/questions/import").file(csvFile(csv)).with(as(recruiter)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("coverage reports the shortfall against each skill's target")
    void coverageReportsShortfall() throws Exception {
        createAs(admin, mcq("Which construct guarantees a resource is closed?"));

        mockMvc.perform(get("/api/v1/admin/questions/counts").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApproved").value(1))
                .andExpect(jsonPath("$.skills[0].skillCode").value("JAVA"))
                .andExpect(jsonPath("$.skills[0].approvedCount").value(1))
                .andExpect(jsonPath("$.skills[0].targetMet").value(false));
    }

    @Test
    @DisplayName("the specification's short catalog paths resolve")
    void shortCatalogPathsResolve() throws Exception {
        mockMvc.perform(get("/api/v1/skills").with(as(candidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get("/api/v1/job-roles").with(as(candidate))).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/technologies").with(as(candidate))).andExpect(status().isOk());
    }

    // --- helpers ----------------------------------------------------------

    private MockMultipartFile csvFile(String csv) {
        return new MockMultipartFile(
                "file", "questions.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private UUID createAs(User user, QuestionRequest request) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/questions")
                                        .with(as(user))
                                        .contentType("application/json")
                                        .content(json(request)))
                        .andExpect(status().isCreated())
                        .andReturn();
        return UUID.fromString(
                objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private QuestionRequest mcq(String text) {
        return base(
                text,
                QuestionType.MCQ_SINGLE,
                List.of(
                        new QuestionOptionRequest("A", "First answer", true, "Because", 0),
                        new QuestionOptionRequest("B", "Second answer", false, null, 1),
                        new QuestionOptionRequest("C", "Third answer", false, null, 2)));
    }

    private QuestionRequest base(String text, QuestionType type, List<QuestionOptionRequest> options) {
        return new QuestionRequest(
                text,
                type,
                skill.getId(),
                null,
                "Core",
                null,
                0,
                120,
                null,
                Difficulty.MEDIUM,
                null,
                null,
                "An explanation shown after submission.",
                BigDecimal.ONE,
                BigDecimal.ONE,
                90,
                "unit-test",
                false,
                options,
                List.of("collections"),
                List.of(),
                List.of());
    }
}
