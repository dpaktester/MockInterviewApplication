package com.nextroundprep.recruiter;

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
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.organization.repository.OrganizationRepository;
import com.nextroundprep.question.entity.Difficulty;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.question.entity.QuestionType;
import com.nextroundprep.question.entity.ReviewStatus;
import com.nextroundprep.question.repository.QuestionRepository;
import com.nextroundprep.results.dto.CandidateFeedbackRequest;
import com.nextroundprep.results.dto.InterviewFeedbackRequest;
import com.nextroundprep.results.entity.Recommendation;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The recruiter review surface and both kinds of feedback.
 *
 * <p>The properties under test are organisational: a recruiter sees their own
 * organisation's candidates and nobody else's, a private practice run with no
 * organisation stays private however the ids line up, one recruiter's
 * confidential write-up is not readable by another, and the candidate never
 * sees any of it.
 */
class RecruiterFlowTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private JobFamilyRepository jobFamilyRepository;
    @Autowired private JobRoleRepository jobRoleRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private OrganizationRepository organizationRepository;

    private Skill java;
    private JobRole jobRole;
    private User candidate;
    private User rivalCandidate;
    private User soloCandidate;
    private User recruiter;
    private User colleagueRecruiter;
    private User rivalRecruiter;
    private User admin;

    @BeforeEach
    void seedFixtures() {
        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        java = skillRepository.save(new Skill(category, "JAVA", "Java"));
        JobFamily family = jobFamilyRepository.save(new JobFamily("ENG", "Engineering"));
        jobRole = jobRoleRepository.save(new JobRole(family, "BE_ENG", "Backend Engineer"));

        Organization acme = organizationRepository.save(new Organization("Acme", "acme"));
        Organization rival = organizationRepository.save(new Organization("Rival", "rival"));

        candidate = inOrg(createUser("rec-candidate@example.com", RoleCode.ROLE_CANDIDATE), acme);
        rivalCandidate =
                inOrg(createUser("rec-rival-candidate@example.com", RoleCode.ROLE_CANDIDATE), rival);
        soloCandidate = createUser("rec-solo-candidate@example.com", RoleCode.ROLE_CANDIDATE);

        recruiter = inOrg(createUser("rec-recruiter@example.com", RoleCode.ROLE_RECRUITER), acme);
        colleagueRecruiter =
                inOrg(createUser("rec-colleague@example.com", RoleCode.ROLE_RECRUITER), acme);
        rivalRecruiter =
                inOrg(createUser("rec-rival-recruiter@example.com", RoleCode.ROLE_RECRUITER), rival);
        admin = createUser("rec-admin@example.com", RoleCode.ROLE_ADMIN);

        for (int i = 0; i < 10; i++) {
            approvedMcq("Recruiter fixture question number " + i, Difficulty.values()[i % 4]);
        }
    }

    private User inOrg(User user, Organization organization) {
        user.setOrganization(organization);
        return userRepository.save(user);
    }

    // --- review queue -----------------------------------------------------

    @Test
    @DisplayName("a recruiter sees sessions from their own organisation")
    void recruiterSeesOwnOrganisation() throws Exception {
        UUID sessionId = completedSession(candidate);
        findSession(sessionList(recruiter), sessionId);
    }

    @Test
    @DisplayName("a recruiter never sees another organisation's sessions")
    void recruiterCannotSeeRivalOrganisation() throws Exception {
        UUID sessionId = completedSession(candidate);
        assertDoesNotContain(sessionList(rivalRecruiter), sessionId);
    }

    @Test
    @DisplayName("a private practice run with no organisation is invisible to recruiters")
    void recruiterCannotSeePrivatePractice() throws Exception {
        UUID sessionId = completedSession(soloCandidate);

        assertDoesNotContain(sessionList(recruiter), sessionId);
        mockMvc.perform(get("/api/v1/sessions/" + sessionId + "/result").with(as(recruiter)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an administrator is not scoped to one organisation")
    void adminSeesEverySession() throws Exception {
        UUID acmeSession = completedSession(candidate);
        UUID rivalSession = completedSession(rivalCandidate);

        JsonNode content = sessionList(admin);
        findSession(content, acmeSession);
        findSession(content, rivalSession);
    }

    @Test
    @DisplayName("the queue filters by candidate")
    void queueFiltersByCandidate() throws Exception {
        UUID mine = completedSession(candidate);
        UUID theirs = completedSession(rivalCandidate);

        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/recruiter/sessions")
                                        .param("candidateId", candidate.getId().toString())
                                        .param("size", "50")
                                        .with(as(admin)))
                        .andExpect(status().isOk())
                        .andReturn();
        JsonNode content =
                objectMapper.readTree(result.getResponse().getContentAsString()).get("content");

        findSession(content, mine);
        assertDoesNotContain(content, theirs);
    }

    @Test
    @DisplayName("the queue reports the score once the session has been scored")
    void queueCarriesScore() throws Exception {
        UUID sessionId = completedSession(candidate);
        mockMvc.perform(get("/api/v1/sessions/" + sessionId + "/result").with(as(recruiter)))
                .andExpect(status().isOk());

        JsonNode row = findSession(sessionList(recruiter), sessionId);
        assertThat(row.get("scored").asBoolean()).isTrue();
        assertThat(row.get("overallPercentage").asDouble()).isEqualTo(100.0);
        assertThat(row.get("candidateEmail").asText()).isEqualTo(candidate.getEmail());
    }

    @Test
    @DisplayName("a candidate cannot open the recruiter queue")
    void candidateCannotUseRecruiterQueue() throws Exception {
        mockMvc.perform(get("/api/v1/recruiter/sessions").with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    // --- answer review ----------------------------------------------------

    @Test
    @DisplayName("the answer view hands out the answer id that rubric scoring needs")
    void answerViewCarriesAnswerId() throws Exception {
        UUID sessionId = completedSession(candidate);

        JsonNode answers =
                readJson("/api/v1/recruiter/sessions/" + sessionId + "/answers", recruiter);

        assertThat(answers).isNotEmpty();
        JsonNode first = answers.get(0);
        assertThat(first.hasNonNull("answerId")).isTrue();
        assertThat(first.hasNonNull("assessmentQuestionId")).isTrue();
        assertThat(first.hasNonNull("questionText")).isTrue();
        assertThat(UUID.fromString(first.get("answerId").asText()))
                .isNotEqualTo(UUID.fromString(first.get("assessmentQuestionId").asText()));

        mockMvc.perform(
                        get("/api/v1/answers/" + first.get("answerId").asText() + "/rubric-scores")
                                .with(as(recruiter)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("answers are returned in the order the candidate saw them")
    void answerViewIsOrdered() throws Exception {
        UUID sessionId = completedSession(candidate);

        JsonNode answers =
                readJson("/api/v1/recruiter/sessions/" + sessionId + "/answers", recruiter);

        int previous = Integer.MIN_VALUE;
        for (JsonNode answer : answers) {
            int order = answer.get("displayOrder").asInt();
            assertThat(order).isGreaterThanOrEqualTo(previous);
            previous = order;
        }
    }

    @Test
    @DisplayName("a recruiter from another organisation cannot read the answers")
    void rivalRecruiterCannotReadAnswers() throws Exception {
        UUID sessionId = completedSession(candidate);

        // 404 rather than 403: the shared guard masks sessions the caller may
        // not read, so a rival recruiter cannot confirm that an id even exists.
        mockMvc.perform(
                        get("/api/v1/recruiter/sessions/" + sessionId + "/answers")
                                .with(as(rivalRecruiter)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a candidate cannot read the reviewer's answer view")
    void candidateCannotReadAnswerView() throws Exception {
        UUID sessionId = completedSession(candidate);

        mockMvc.perform(
                        get("/api/v1/recruiter/sessions/" + sessionId + "/answers")
                                .with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    // --- interview feedback -----------------------------------------------

    @Test
    @DisplayName("a recruiter writes a confidential interview write-up")
    void recruiterWritesFeedback() throws Exception {
        UUID sessionId = completedSession(candidate);

        mockMvc.perform(
                        put(interviewPath(sessionId))
                                .with(as(recruiter))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new InterviewFeedbackRequest(
                                                        Recommendation.YES,
                                                        "Clear reasoning",
                                                        "Thin on concurrency",
                                                        "Follow up on the caching answer",
                                                        null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallRecommendation").value("YES"))
                .andExpect(jsonPath("$.strengths").value("Clear reasoning"));
    }

    @Test
    @DisplayName("submitting a write-up twice edits it rather than duplicating it")
    void feedbackIsAnUpsert() throws Exception {
        UUID sessionId = completedSession(candidate);
        writeFeedback(sessionId, recruiter, Recommendation.NEUTRAL);
        writeFeedback(sessionId, recruiter, Recommendation.STRONG_YES);

        JsonNode list = readJson(interviewPath(sessionId), recruiter);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("overallRecommendation").asText()).isEqualTo("STRONG_YES");
    }

    @Test
    @DisplayName("one recruiter cannot read a colleague's write-up")
    void feedbackIsPrivateToItsAuthor() throws Exception {
        UUID sessionId = completedSession(candidate);
        writeFeedback(sessionId, recruiter, Recommendation.NO);

        assertThat(readJson(interviewPath(sessionId), colleagueRecruiter)).isEmpty();
    }

    @Test
    @DisplayName("an administrator can read every write-up on a session")
    void adminReadsAllFeedback() throws Exception {
        UUID sessionId = completedSession(candidate);
        writeFeedback(sessionId, recruiter, Recommendation.YES);
        writeFeedback(sessionId, colleagueRecruiter, Recommendation.NO);

        assertThat(readJson(interviewPath(sessionId), admin)).hasSize(2);
    }

    @Test
    @DisplayName("the candidate cannot read what a recruiter wrote about them")
    void candidateCannotReadInterviewFeedback() throws Exception {
        UUID sessionId = completedSession(candidate);
        writeFeedback(sessionId, recruiter, Recommendation.NO);

        mockMvc.perform(get(interviewPath(sessionId)).with(as(candidate)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a recruiter from another organisation cannot write on the session at all")
    void rivalRecruiterCannotWriteFeedback() throws Exception {
        UUID sessionId = completedSession(candidate);

        mockMvc.perform(
                        put(interviewPath(sessionId))
                                .with(as(rivalRecruiter))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new InterviewFeedbackRequest(
                                                        Recommendation.YES, null, null, null, null))))
                .andExpect(status().isNotFound());
    }

    // --- candidate feedback -----------------------------------------------

    @Test
    @DisplayName("a candidate leaves a note on their own session and can edit it")
    void candidateLeavesNote() throws Exception {
        UUID sessionId = completedSession(candidate);

        saveNote(sessionId, candidate, "Felt rushed on section two", 3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(3));
        saveNote(sessionId, candidate, "Actually it was fine", 4)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4));

        assertThat(readJson(candidatePath(sessionId), candidate)).hasSize(1);
    }

    @Test
    @DisplayName("a recruiter cannot leave a note as the candidate")
    void recruiterCannotLeaveCandidateNote() throws Exception {
        UUID sessionId = completedSession(candidate);
        saveNote(sessionId, recruiter, "Not mine to write", null)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an empty note is rejected")
    void emptyNoteIsRejected() throws Exception {
        UUID sessionId = completedSession(candidate);
        saveNote(sessionId, candidate, "   ", null).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("only the author can delete their note")
    void onlyAuthorDeletesTheirNote() throws Exception {
        UUID sessionId = completedSession(candidate);
        saveNote(sessionId, candidate, "A note to remove", 2).andExpect(status().isOk());

        UUID feedbackId =
                UUID.fromString(readJson(candidatePath(sessionId), candidate).get(0).get("id").asText());

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                                        "/api/v1/feedback/candidate/" + feedbackId)
                                .with(as(recruiter)))
                .andExpect(status().isNotFound());

        mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                                        "/api/v1/feedback/candidate/" + feedbackId)
                                .with(as(candidate)))
                .andExpect(status().isNoContent());

        assertThat(readJson(candidatePath(sessionId), candidate)).isEmpty();
    }

    // --- helpers ----------------------------------------------------------

    private String interviewPath(UUID sessionId) {
        return "/api/v1/feedback/sessions/" + sessionId + "/interview";
    }

    private String candidatePath(UUID sessionId) {
        return "/api/v1/feedback/sessions/" + sessionId + "/candidate";
    }

    private org.springframework.test.web.servlet.ResultActions saveNote(
            UUID sessionId, User author, String content, Integer rating) throws Exception {
        return mockMvc.perform(
                put(candidatePath(sessionId))
                        .with(as(author))
                        .contentType("application/json")
                        .content(json(new CandidateFeedbackRequest(content, rating))));
    }

    private void writeFeedback(UUID sessionId, User author, Recommendation recommendation)
            throws Exception {
        mockMvc.perform(
                        put(interviewPath(sessionId))
                                .with(as(author))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new InterviewFeedbackRequest(
                                                        recommendation,
                                                        "Strengths",
                                                        "Concerns",
                                                        "Notes",
                                                        null))))
                .andExpect(status().isOk());
    }

    private JsonNode readJson(String path, User viewer) throws Exception {
        MvcResult result =
                mockMvc.perform(get(path).with(as(viewer))).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode sessionList(User viewer) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                get("/api/v1/recruiter/sessions").param("size", "50").with(as(viewer)))
                        .andExpect(status().isOk())
                        .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("content");
    }

    private JsonNode findSession(JsonNode content, UUID sessionId) {
        for (JsonNode row : content) {
            if (sessionId.toString().equals(row.get("sessionId").asText())) {
                return row;
            }
        }
        throw new AssertionError("Session " + sessionId + " is not in the queue");
    }

    private void assertDoesNotContain(JsonNode content, UUID sessionId) {
        for (JsonNode row : content) {
            assertThat(row.get("sessionId").asText()).isNotEqualTo(sessionId.toString());
        }
    }

    /** Creates, answers and submits an objective interview for the given candidate. */
    private UUID completedSession(User owner) throws Exception {
        InterviewConfigRequest config =
                new InterviewConfigRequest(
                        jobRole.getId(),
                        3,
                        0,
                        List.of(java.getId()),
                        20,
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
                        7L);

        MvcResult created =
                mockMvc.perform(
                                post("/api/v1/assessments")
                                        .with(as(owner))
                                        .contentType("application/json")
                                        .content(json(config)))
                        .andExpect(status().isCreated())
                        .andReturn();

        UUID sessionId =
                UUID.fromString(
                        objectMapper
                                .readTree(created.getResponse().getContentAsString())
                                .get("id")
                                .asText());

        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/start").with(as(owner)))
                .andExpect(status().isOk());

        MvcResult served =
                mockMvc.perform(
                                get("/api/v1/assessments/" + sessionId + "/questions").with(as(owner)))
                        .andExpect(status().isOk())
                        .andReturn();

        for (JsonNode question : objectMapper.readTree(served.getResponse().getContentAsString())) {
            UUID assessmentQuestionId =
                    UUID.fromString(question.get("assessmentQuestionId").asText());
            Question stored = questionByRef(question.get("publicRef").asText());
            UUID correctOption =
                    stored.getOptions().stream()
                            .filter(QuestionOption::isCorrect)
                            .map(QuestionOption::getId)
                            .findFirst()
                            .orElseThrow();

            mockMvc.perform(
                            put("/api/v1/assessments/"
                                            + sessionId
                                            + "/questions/"
                                            + assessmentQuestionId
                                            + "/answer")
                                    .with(as(owner))
                                    .contentType("application/json")
                                    .content(
                                            json(
                                                    new SaveAnswerRequest(
                                                            null, null, List.of(correctOption), 20, false))))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/assessments/" + sessionId + "/submit").with(as(owner)))
                .andExpect(status().isOk());

        return sessionId;
    }

    private Question questionByRef(String publicRef) {
        return questionRepository.findAll().stream()
                .filter(question -> publicRef.equals(question.getPublicRef()))
                .findFirst()
                .orElseThrow();
    }

    private void approvedMcq(String text, Difficulty difficulty) {
        Question question =
                new Question(
                        "Q-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                        text,
                        QuestionType.MCQ_SINGLE,
                        java);
        question.setDifficulty(difficulty);
        question.setReviewStatus(ReviewStatus.APPROVED);
        question.setActive(true);
        question.setMaxScore(BigDecimal.ONE);
        question.setMinExperienceMonths(0);
        question.setEstimatedTimeSeconds(60);
        question.setNormalizedText(text.trim().toLowerCase(Locale.ROOT));
        question.setContentHash(UUID.randomUUID().toString());

        QuestionOption right = new QuestionOption(question, "A", "The right answer", true);
        right.setDisplayOrder(0);
        QuestionOption wrong = new QuestionOption(question, "B", "A wrong answer", false);
        wrong.setDisplayOrder(1);
        question.addOption(right);
        question.addOption(wrong);

        questionRepository.save(question);
    }
}
