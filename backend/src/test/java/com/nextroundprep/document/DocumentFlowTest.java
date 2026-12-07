package com.nextroundprep.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.nextroundprep.catalog.entity.JobFamily;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.entity.SkillCategory;
import com.nextroundprep.catalog.repository.JobFamilyRepository;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.SkillCategoryRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.document.dto.ConfirmSkillsRequest;
import com.nextroundprep.document.dto.JobDescriptionRequest;
import com.nextroundprep.document.service.ExperienceDetector;
import com.nextroundprep.document.service.SkillExtractor;
import com.nextroundprep.organization.entity.Organization;
import com.nextroundprep.organization.repository.OrganizationRepository;
import com.nextroundprep.support.AbstractWebTest;
import com.nextroundprep.user.entity.RoleCode;
import com.nextroundprep.user.entity.User;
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
 * Résumé and job-description handling.
 *
 * <p>Two properties matter most here. The first is that <b>an unreadable
 * document never blocks the candidate</b>: upload is optional by
 * specification, so a corrupt or image-only file is recorded as failed and
 * the wizard carries on, rather than returning an error the candidate cannot
 * act on. The second is that these are <b>private documents</b> — a résumé is
 * visible to nobody but its owner, and a job description only widens when its
 * owner deliberately shares it.
 *
 * <p>The skill matcher is exercised directly as well, because the rule that
 * "Java" must not match "JavaScript" is the difference between a useful
 * suggestion list and one the candidate learns to ignore.
 */
class DocumentFlowTest extends AbstractWebTest {

    @Autowired private SkillRepository skillRepository;
    @Autowired private SkillCategoryRepository skillCategoryRepository;
    @Autowired private JobFamilyRepository jobFamilyRepository;
    @Autowired private JobRoleRepository jobRoleRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private SkillExtractor skillExtractor;
    @Autowired private ExperienceDetector experienceDetector;

    private JobRole jobRole;
    private User candidate;
    private User otherCandidate;
    private User colleague;

    @BeforeEach
    void seedFixtures() {
        SkillCategory category =
                skillCategoryRepository.save(new SkillCategory("BACKEND", "Backend"));
        skillRepository.save(new Skill(category, "JAVA", "Java"));
        skillRepository.save(new Skill(category, "JS", "JavaScript"));
        skillRepository.save(new Skill(category, "KUBERNETES", "Kubernetes"));

        JobFamily family = jobFamilyRepository.save(new JobFamily("ENG", "Engineering"));
        jobRole = jobRoleRepository.save(new JobRole(family, "BE_ENG", "Backend Engineer"));

        Organization acme = organizationRepository.save(new Organization("Acme", "acme"));

        candidate = createUser("doc-candidate@example.com", RoleCode.ROLE_CANDIDATE);
        candidate.setOrganization(acme);
        candidate = userRepository.save(candidate);

        colleague = createUser("doc-colleague@example.com", RoleCode.ROLE_CANDIDATE);
        colleague.setOrganization(acme);
        colleague = userRepository.save(colleague);

        otherCandidate = createUser("doc-outsider@example.com", RoleCode.ROLE_CANDIDATE);
    }

    // --- résumé upload ----------------------------------------------------

    @Test
    @DisplayName("a text résumé is parsed and its skills proposed with evidence")
    void textResumeIsParsed() throws Exception {
        JsonNode resume =
                uploadResume(
                        candidate,
                        "cv.txt",
                        """
                        Jane Doe
                        Backend engineer with 7 years of experience.
                        Built services in Java and deployed them on Kubernetes.
                        """);

        assertThat(resume.get("parseStatus").asText()).isEqualTo("COMPLETED");
        assertThat(resume.get("detectedExperienceMonths").asInt()).isEqualTo(84);

        assertThat(skillNames(resume)).contains("Java", "Kubernetes");
        assertThat(resume.get("skills").get(0).get("evidenceSnippet").asText()).isNotBlank();
    }

    @Test
    @DisplayName("a résumé mentioning JavaScript does not propose Java")
    void wholeWordMatchingOnly() throws Exception {
        JsonNode resume =
                uploadResume(candidate, "cv.txt", "Front-end developer specialising in JavaScript.");

        assertThat(skillNames(resume)).containsExactly("JavaScript");
    }

    @Test
    @DisplayName("an unreadable file is recorded as failed rather than rejected")
    void unreadableFileDoesNotBlockTheCandidate() throws Exception {
        // A valid PDF header followed by rubbish: it passes the sniff and
        // then fails inside the parser, which is the realistic bad case.
        byte[] content = "%PDF-1.4\nnot actually a pdf".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file =
                new MockMultipartFile("file", "broken.pdf", "application/pdf", content);

        MvcResult result =
                mockMvc.perform(multipart("/api/v1/documents/resumes").file(file).with(as(candidate)))
                        .andExpect(status().isCreated())
                        .andReturn();

        JsonNode resume = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(resume.get("parseStatus").asText()).isIn("FAILED", "UNSUPPORTED");
        assertThat(resume.get("parseError").asText()).isNotBlank();
    }

    @Test
    @DisplayName("a document with no readable text says so")
    void emptyDocumentIsReported() throws Exception {
        JsonNode resume = uploadResume(candidate, "blank.txt", "   \n  \n");
        assertThat(resume.get("parseStatus").asText()).isEqualTo("UNSUPPORTED");
        assertThat(resume.get("parseError").asText()).contains("No text");
    }

    @Test
    @DisplayName("an executable is refused before anything is stored")
    void disallowedContentTypeIsRefused() throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file", "payload.exe", "application/x-msdownload", new byte[] {0x4D, 0x5A});

        mockMvc.perform(multipart("/api/v1/documents/resumes").file(file).with(as(candidate)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("an empty upload is rejected")
    void emptyUploadIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cv.txt", "text/plain", new byte[0]);

        mockMvc.perform(multipart("/api/v1/documents/resumes").file(file).with(as(candidate)))
                .andExpect(status().isBadRequest());
    }

    // --- résumé privacy ---------------------------------------------------

    @Test
    @DisplayName("a résumé is invisible to every other account")
    void resumeIsPrivate() throws Exception {
        UUID resumeId = resumeId(uploadResume(candidate, "cv.txt", "Java engineer."));

        mockMvc.perform(get("/api/v1/documents/resumes/" + resumeId).with(as(otherCandidate)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/documents/resumes/" + resumeId).with(as(otherCandidate)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/documents/resumes").with(as(otherCandidate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("the list view omits the extracted text")
    void listOmitsExtractedText() throws Exception {
        uploadResume(candidate, "cv.txt", "Java engineer with plenty to say.");

        MvcResult result =
                mockMvc.perform(get("/api/v1/documents/resumes").with(as(candidate)))
                        .andExpect(status().isOk())
                        .andReturn();
        JsonNode list = objectMapper.readTree(result.getResponse().getContentAsString());

        assertThat(list).hasSize(1);
        assertThat(list.get(0).hasNonNull("extractedText")).isFalse();
    }

    @Test
    @DisplayName("the owner can delete their résumé")
    void ownerDeletesResume() throws Exception {
        UUID resumeId = resumeId(uploadResume(candidate, "cv.txt", "Java engineer."));

        mockMvc.perform(delete("/api/v1/documents/resumes/" + resumeId).with(as(candidate)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/documents/resumes/" + resumeId).with(as(candidate)))
                .andExpect(status().isNotFound());
    }

    // --- skill confirmation ----------------------------------------------

    @Test
    @DisplayName("the candidate confirms and rejects proposed skills")
    void candidateDecidesOnProposals() throws Exception {
        JsonNode resume =
                uploadResume(candidate, "cv.txt", "Java engineer who has also touched Kubernetes.");
        UUID resumeId = resumeId(resume);

        UUID javaProposal = proposalFor(resume, "Java");
        UUID kubernetesProposal = proposalFor(resume, "Kubernetes");

        MvcResult result =
                mockMvc.perform(
                                put("/api/v1/documents/resumes/" + resumeId + "/skills")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(
                                                json(
                                                        new ConfirmSkillsRequest(
                                                                List.of(javaProposal),
                                                                List.of(kubernetesProposal)))))
                        .andExpect(status().isOk())
                        .andReturn();

        JsonNode updated = objectMapper.readTree(result.getResponse().getContentAsString());
        for (JsonNode proposal : updated.get("skills")) {
            if ("Java".equals(proposal.get("skillName").asText())) {
                assertThat(proposal.get("confirmed").asBoolean()).isTrue();
            }
            if ("Kubernetes".equals(proposal.get("skillName").asText())) {
                assertThat(proposal.get("rejected").asBoolean()).isTrue();
                assertThat(proposal.get("confirmed").asBoolean()).isFalse();
            }
        }
    }

    @Test
    @DisplayName("a decision naming nothing is rejected as an accidental no-op")
    void emptyDecisionIsRejected() throws Exception {
        UUID resumeId = resumeId(uploadResume(candidate, "cv.txt", "Java engineer."));

        mockMvc.perform(
                        put("/api/v1/documents/resumes/" + resumeId + "/skills")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(json(new ConfirmSkillsRequest(List.of(), List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a proposal id from another résumé is refused")
    void foreignProposalIdIsRefused() throws Exception {
        UUID resumeId = resumeId(uploadResume(candidate, "cv.txt", "Java engineer."));

        mockMvc.perform(
                        put("/api/v1/documents/resumes/" + resumeId + "/skills")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new ConfirmSkillsRequest(
                                                        List.of(UUID.randomUUID()), List.of()))))
                .andExpect(status().isNotFound());
    }

    // --- job descriptions -------------------------------------------------

    @Test
    @DisplayName("a pasted job description is stored and its skills matched")
    void pastedJobDescriptionIsMatched() throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/documents/job-descriptions")
                                        .with(as(candidate))
                                        .contentType("application/json")
                                        .content(
                                                json(
                                                        new JobDescriptionRequest(
                                                                "Senior Backend Engineer",
                                                                "Acme",
                                                                "You will write Java services and run them on Kubernetes.",
                                                                jobRole.getId(),
                                                                36,
                                                                120,
                                                                false))))
                        .andExpect(status().isCreated())
                        .andReturn();

        JsonNode jd = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(jd.get("parseStatus").asText()).isEqualTo("COMPLETED");
        assertThat(jd.get("jobRoleTitle").asText()).isEqualTo("Backend Engineer");
        assertThat(jd.get("owned").asBoolean()).isTrue();
        assertThat(skillNames(jd)).contains("Java", "Kubernetes");
    }

    @Test
    @DisplayName("an unshared job description is invisible to a colleague")
    void unsharedJobDescriptionIsPrivate() throws Exception {
        UUID id = createJobDescription(candidate, "Private role", false);

        mockMvc.perform(get("/api/v1/documents/job-descriptions/" + id).with(as(colleague)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("sharing a job description reaches the organisation and nobody else")
    void sharedJobDescriptionReachesTheOrganisation() throws Exception {
        UUID id = createJobDescription(candidate, "Shared role", true);

        mockMvc.perform(get("/api/v1/documents/job-descriptions/" + id).with(as(colleague)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owned").value(false));

        // The outsider has no organisation at all; "shared" must not mean
        // "shared with everyone who also has no organisation".
        mockMvc.perform(get("/api/v1/documents/job-descriptions/" + id).with(as(otherCandidate)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a colleague cannot edit or delete a shared job description")
    void sharedIsReadableNotWritable() throws Exception {
        UUID id = createJobDescription(candidate, "Shared role", true);

        mockMvc.perform(
                        put("/api/v1/documents/job-descriptions/" + id)
                                .with(as(colleague))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new JobDescriptionRequest(
                                                        "Hijacked",
                                                        null,
                                                        "Different text",
                                                        null,
                                                        null,
                                                        null,
                                                        true))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/documents/job-descriptions/" + id).with(as(colleague)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an inverted experience range is rejected")
    void invertedExperienceRangeIsRejected() throws Exception {
        mockMvc.perform(
                        post("/api/v1/documents/job-descriptions")
                                .with(as(candidate))
                                .contentType("application/json")
                                .content(
                                        json(
                                                new JobDescriptionRequest(
                                                        "Impossible role", null, "Java", null, 120, 36, false))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("the list shows own and shared descriptions, never a stranger's")
    void listRespectsVisibility() throws Exception {
        createJobDescription(candidate, "Mine private", false);
        createJobDescription(candidate, "Mine shared", true);
        createJobDescription(otherCandidate, "Not mine", true);

        MvcResult result =
                mockMvc.perform(get("/api/v1/documents/job-descriptions").with(as(colleague)))
                        .andExpect(status().isOk())
                        .andReturn();
        JsonNode page = objectMapper.readTree(result.getResponse().getContentAsString());

        assertThat(page.get("content").findValuesAsText("title")).containsExactly("Mine shared");
    }

    // --- unit-level checks on the matchers --------------------------------

    @Test
    @DisplayName("the matcher is case-insensitive but never a substring match")
    void matcherIsWholeWordAndCaseInsensitive() {
        assertThat(names(skillExtractor.extract("I know JAVA well."))).containsExactly("Java");
        assertThat(names(skillExtractor.extract("JavaScript only"))).containsExactly("JavaScript");
        assertThat(names(skillExtractor.extract("Nothing relevant here"))).isEmpty();
    }

    @Test
    @DisplayName("a repeated mention scores higher than a single one")
    void repeatedMentionsRaiseConfidence() {
        var once = skillExtractor.extract("Java.").get(0);
        var thrice = skillExtractor.extract("Java. Java. Java.").get(0);
        assertThat(thrice.confidence()).isGreaterThan(once.confidence());
    }

    @Test
    @DisplayName("experience is detected only when it is stated plainly")
    void experienceDetection() {
        assertThat(experienceDetector.detect("5 years of experience")).isEqualTo(60);
        assertThat(experienceDetector.detect("8+ years experience in backend")).isEqualTo(96);
        assertThat(experienceDetector.detect("Worked 2019-2024 at Acme")).isNull();
        assertThat(experienceDetector.detect("")).isNull();
    }

    // --- helpers ----------------------------------------------------------

    private List<String> names(List<SkillExtractor.Match> matches) {
        return matches.stream().map(match -> match.skill().getName()).toList();
    }

    private List<String> skillNames(JsonNode document) {
        return document.get("skills").findValuesAsText("skillName");
    }

    private UUID resumeId(JsonNode resume) {
        return UUID.fromString(resume.get("id").asText());
    }

    private UUID proposalFor(JsonNode resume, String skillName) {
        for (JsonNode proposal : resume.get("skills")) {
            if (skillName.equals(proposal.get("skillName").asText())) {
                return UUID.fromString(proposal.get("id").asText());
            }
        }
        throw new AssertionError("No proposal for " + skillName);
    }

    private JsonNode uploadResume(User owner, String filename, String body) throws Exception {
        MockMultipartFile file =
                new MockMultipartFile(
                        "file", filename, "text/plain", body.getBytes(StandardCharsets.UTF_8));
        MvcResult result =
                mockMvc.perform(multipart("/api/v1/documents/resumes").file(file).with(as(owner)))
                        .andExpect(status().isCreated())
                        .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private UUID createJobDescription(User owner, String title, boolean shared) throws Exception {
        MvcResult result =
                mockMvc.perform(
                                post("/api/v1/documents/job-descriptions")
                                        .with(as(owner))
                                        .contentType("application/json")
                                        .content(
                                                json(
                                                        new JobDescriptionRequest(
                                                                title,
                                                                "Acme",
                                                                "We need a Java engineer.",
                                                                null,
                                                                null,
                                                                null,
                                                                shared))))
                        .andExpect(status().isCreated())
                        .andReturn();
        return UUID.fromString(
                objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }
}
