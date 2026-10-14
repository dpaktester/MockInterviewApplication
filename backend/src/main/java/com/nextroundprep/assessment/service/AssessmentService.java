package com.nextroundprep.assessment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextroundprep.assessment.dto.AnswerStateResponse;
import com.nextroundprep.assessment.dto.InterviewConfigRequest;
import com.nextroundprep.assessment.dto.SaveAnswerRequest;
import com.nextroundprep.assessment.dto.ServedQuestionResponse;
import com.nextroundprep.assessment.dto.SessionResponse;
import com.nextroundprep.assessment.dto.SessionSectionResponse;
import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.entity.AssessmentQuestionStatus;
import com.nextroundprep.assessment.entity.AssessmentSession;
import com.nextroundprep.assessment.entity.AssessmentSessionSection;
import com.nextroundprep.assessment.entity.CandidateAnswer;
import com.nextroundprep.assessment.entity.DifficultyPreference;
import com.nextroundprep.assessment.entity.SectionStatus;
import com.nextroundprep.assessment.entity.SectionType;
import com.nextroundprep.assessment.entity.SessionMode;
import com.nextroundprep.assessment.entity.SessionStatus;
import com.nextroundprep.assessment.repository.AssessmentQuestionRepository;
import com.nextroundprep.assessment.repository.AssessmentSessionRepository;
import com.nextroundprep.assessment.repository.CandidateAnswerRepository;
import com.nextroundprep.candidate.entity.CandidateProfile;
import com.nextroundprep.candidate.repository.CandidateProfileRepository;
import com.nextroundprep.catalog.entity.JobRole;
import com.nextroundprep.catalog.entity.Skill;
import com.nextroundprep.catalog.repository.JobRoleRepository;
import com.nextroundprep.catalog.repository.SkillRepository;
import com.nextroundprep.coding.repository.CodingChallengeRepository;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.exception.ConflictException;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.UnknownReferenceException;
import com.nextroundprep.document.repository.JobDescriptionRepository;
import com.nextroundprep.document.repository.ResumeRepository;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.question.entity.Question;
import com.nextroundprep.question.entity.QuestionOption;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and runs mock interviews.
 *
 * <p>Everything the candidate can do during a run passes through here so that
 * the two rules that matter — only the owner may touch a session, and nothing
 * may change after submission — are enforced in one place rather than per
 * endpoint.
 */
@Service
public class AssessmentService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentService.class);

    /** Rough pacing used to turn a requested duration into question counts. */
    private static final int OBJECTIVE_SECONDS_PER_QUESTION = 90;

    private static final int CODING_SECONDS_PER_QUESTION = 900;
    private static final int BEHAVIORAL_SECONDS_PER_QUESTION = 240;

    private final AssessmentSessionRepository sessions;
    private final AssessmentQuestionRepository assessmentQuestions;
    private final CandidateAnswerRepository answers;
    private final QuestionSelectionEngine selectionEngine;
    private final ScoringService scoringService;
    private final SkillRepository skills;
    private final JobRoleRepository jobRoles;
    private final UserRepository users;
    private final CandidateProfileRepository profiles;
    private final ResumeRepository resumes;
    private final JobDescriptionRepository jobDescriptions;
    private final CodingChallengeRepository codingChallenges;
    private final ObjectMapper objectMapper;

    public AssessmentService(
            AssessmentSessionRepository sessions,
            AssessmentQuestionRepository assessmentQuestions,
            CandidateAnswerRepository answers,
            QuestionSelectionEngine selectionEngine,
            ScoringService scoringService,
            SkillRepository skills,
            JobRoleRepository jobRoles,
            UserRepository users,
            CandidateProfileRepository profiles,
            ResumeRepository resumes,
            JobDescriptionRepository jobDescriptions,
            CodingChallengeRepository codingChallenges,
            ObjectMapper objectMapper) {
        this.sessions = sessions;
        this.assessmentQuestions = assessmentQuestions;
        this.answers = answers;
        this.selectionEngine = selectionEngine;
        this.scoringService = scoringService;
        this.skills = skills;
        this.jobRoles = jobRoles;
        this.users = users;
        this.profiles = profiles;
        this.resumes = resumes;
        this.jobDescriptions = jobDescriptions;
        this.codingChallenges = codingChallenges;
        this.objectMapper = objectMapper;
    }

    // --- creation ---------------------------------------------------------

    /** Runs the setup wizard: validates the configuration and builds the interview. */
    @Transactional
    public SessionResponse create(AppUserPrincipal principal, InterviewConfigRequest request) {
        User candidate =
                users.findById(principal.id())
                        .orElseThrow(() -> new NotFoundException("User not found"));

        JobRole jobRole =
                jobRoles.findById(request.jobRoleId())
                        .orElseThrow(
                                () ->
                                        new UnknownReferenceException(
                                                "Job role " + request.jobRoleId() + " not found"));

        List<Skill> selectedSkills = resolveSkills(request.skillIds());
        List<SectionType> sectionTypes = distinctSections(request.sectionTypes());

        AssessmentSession session =
                new AssessmentSession(candidate, titleFor(jobRole, sectionTypes));
        session.setJobRole(jobRole);
        session.setOrganizationId(
                candidate.getOrganization() == null ? null : candidate.getOrganization().getId());
        session.setMode(request.modeOrDefault());
        session.setDifficultyPreference(request.difficultyPreferenceOrDefault());
        session.setAdaptive(request.difficultyPreferenceOrDefault().isAdaptive());
        session.setRequestedDurationMinutes(request.durationMinutes());
        session.setResumeId(requireOwnResume(request.resumeId(), candidate));
        session.setJobDescriptionId(requireUsableJobDescription(request.jobDescriptionId(), candidate));
        session.setConfigurationJson(serialize(request));

        // The wizard's stated experience wins over the stored profile: the
        // candidate may legitimately want to practise at a different level.
        session.setExperienceMonthsSnapshot(request.totalExperienceMonths());
        profiles.findByUserId(candidate.getId()).ifPresent(session::snapshotFrom);
        session.setExperienceMonthsSnapshot(request.totalExperienceMonths());

        applyWeights(session, sectionTypes);

        List<String> warnings = new ArrayList<>();
        buildSections(session, request, sectionTypes, selectedSkills, warnings);

        if (session.getQuestions().isEmpty()) {
            throw new NoQuestionsAvailableException(
                    "The question bank holds nothing matching this configuration. Select more"
                            + " skills, change the difficulty, or ask an administrator to add"
                            + " questions.");
        }

        AssessmentSession saved = sessions.save(session);
        log.info(
                "Created session {} for candidate {} with {} question(s)",
                saved.getId(),
                candidate.getId(),
                saved.getQuestions().size());
        return toResponse(saved, warnings, Instant.now());
    }

    /**
     * A résumé may only be attached by the candidate who uploaded it.
     *
     * <p>Without this check the wizard would accept any résumé id and record
     * it on the session, which is a reference to another candidate's private
     * document even if nothing currently reads it back.
     */
    private UUID requireOwnResume(UUID resumeId, User candidate) {
        if (resumeId == null) {
            return null;
        }
        return resumes
                .findById(resumeId)
                .filter(resume -> resume.isOwnedBy(candidate.getId()))
                .map(resume -> resumeId)
                .orElseThrow(() -> new UnknownReferenceException("Resume " + resumeId + " not found"));
    }

    /** A job description must be the candidate's own, or shared with their organisation. */
    private UUID requireUsableJobDescription(UUID jobDescriptionId, User candidate) {
        if (jobDescriptionId == null) {
            return null;
        }
        UUID organizationId =
                candidate.getOrganization() == null ? null : candidate.getOrganization().getId();
        return jobDescriptions
                .findById(jobDescriptionId)
                .filter(
                        jd ->
                                jd.isOwnedBy(candidate.getId())
                                        || (jd.isShared()
                                                && organizationId != null
                                                && jd.getOrganization() != null
                                                && organizationId.equals(jd.getOrganization().getId())))
                .map(jd -> jobDescriptionId)
                .orElseThrow(
                        () ->
                                new UnknownReferenceException(
                                        "Job description " + jobDescriptionId + " not found"));
    }

    private List<Skill> resolveSkills(List<UUID> skillIds) {
        List<Skill> resolved = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(skillIds)) {
            resolved.add(
                    skills.findById(id)
                            .orElseThrow(
                                    () ->
                                            new UnknownReferenceException(
                                                    "Skill " + id + " not found")));
        }
        return resolved;
    }

    private List<SectionType> distinctSections(List<SectionType> requested) {
        List<SectionType> ordered = new ArrayList<>(new LinkedHashSet<>(requested));
        ordered.sort(Comparator.comparingInt(Enum::ordinal));
        return ordered;
    }

    private String titleFor(JobRole jobRole, List<SectionType> sections) {
        String kind = sections.size() == 1 ? sections.get(0).name().toLowerCase() : "mixed";
        return jobRole.getTitle() + " " + kind + " interview";
    }

    /**
     * Normalises the default 30/50/20 split across only the chosen sections.
     *
     * <p>Required by spec section 11: a candidate who practises coding alone
     * must still be scored out of 100, not out of 50.
     */
    private void applyWeights(AssessmentSession session, List<SectionType> sections) {
        BigDecimal objective =
                sections.contains(SectionType.OBJECTIVE) ? new BigDecimal("30") : BigDecimal.ZERO;
        BigDecimal coding =
                sections.contains(SectionType.CODING) ? new BigDecimal("50") : BigDecimal.ZERO;
        BigDecimal behavioral =
                sections.contains(SectionType.BEHAVIORAL) ? new BigDecimal("20") : BigDecimal.ZERO;
        BigDecimal total = objective.add(coding).add(behavioral);
        if (total.signum() == 0) {
            throw new ValidationException("Select at least one assessment type");
        }
        BigDecimal hundred = new BigDecimal("100");
        session.setObjectiveWeight(
                objective.multiply(hundred).divide(total, 2, java.math.RoundingMode.HALF_UP));
        session.setCodingWeight(
                coding.multiply(hundred).divide(total, 2, java.math.RoundingMode.HALF_UP));
        session.setBehavioralWeight(
                behavioral.multiply(hundred).divide(total, 2, java.math.RoundingMode.HALF_UP));
    }

    private void buildSections(
            AssessmentSession session,
            InterviewConfigRequest request,
            List<SectionType> sectionTypes,
            List<Skill> selectedSkills,
            List<String> warnings) {

        List<UUID> skillIds = selectedSkills.stream().map(Skill::getId).toList();

        // Questions already served to this candidate, unless reuse is allowed.
        Set<UUID> excluded = new HashSet<>();
        boolean allowReuse =
                session.getTemplate() != null && session.getTemplate().isAllowQuestionReuse();
        if (!allowReuse) {
            excluded.addAll(sessions.findQuestionIdsSeenByCandidate(session.getCandidate().getId()));
        }

        int sectionMinutes = Math.max(1, request.durationMinutes() / sectionTypes.size());
        int order = 0;
        int questionOrder = 0;

        for (SectionType sectionType : sectionTypes) {
            AssessmentSessionSection section =
                    new AssessmentSessionSection(
                            session, sectionType, titleOf(sectionType), order++);
            section.setDurationMinutes(sectionMinutes);
            section.setWeight(weightOf(session, sectionType));
            session.addSection(section);

            int wanted = questionCountFor(sectionType, sectionMinutes);
            QuestionSelectionEngine.Result result;
            try {
                result =
                        selectionEngine.select(
                                new QuestionSelectionEngine.Request(
                                        sectionType,
                                        skillIds,
                                        request.totalExperienceMonths(),
                                        request.difficultyPreferenceOrDefault(),
                                        wanted,
                                        excluded,
                                        request.selectionSeed()));
            } catch (NoQuestionsAvailableException e) {
                // One empty section must not sink a multi-section interview;
                // the candidate is told and the rest still runs.
                if (sectionTypes.size() == 1) {
                    throw e;
                }
                warnings.add(e.getMessage());
                section.setStatus(SectionStatus.SKIPPED);
                continue;
            }

            warnings.addAll(result.relaxations());
            for (Question question : result.selected()) {
                AssessmentQuestion served =
                        new AssessmentQuestion(session, section, question, questionOrder++);
                served.setServedAt(Instant.now());
                session.addQuestion(served);
                excluded.add(question.getId());
            }
        }
    }

    private String titleOf(SectionType sectionType) {
        return switch (sectionType) {
            case OBJECTIVE -> "Objective assessment";
            case CODING -> "Coding and problem solving";
            case BEHAVIORAL -> "Behavioral and company fit";
        };
    }

    private BigDecimal weightOf(AssessmentSession session, SectionType sectionType) {
        return switch (sectionType) {
            case OBJECTIVE -> session.getObjectiveWeight();
            case CODING -> session.getCodingWeight();
            case BEHAVIORAL -> session.getBehavioralWeight();
        };
    }

    /** Turns a time budget into a question count using per-type pacing. */
    private int questionCountFor(SectionType sectionType, int sectionMinutes) {
        int seconds = sectionMinutes * 60;
        int perQuestion =
                switch (sectionType) {
                    case OBJECTIVE -> OBJECTIVE_SECONDS_PER_QUESTION;
                    case CODING -> CODING_SECONDS_PER_QUESTION;
                    case BEHAVIORAL -> BEHAVIORAL_SECONDS_PER_QUESTION;
                };
        return Math.max(1, Math.min(50, seconds / perQuestion));
    }

    private String serialize(InterviewConfigRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException e) {
            // The audit copy is a convenience, not a correctness requirement.
            log.warn("Could not serialise interview configuration: {}", e.getMessage());
            return null;
        }
    }

    // --- running ----------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<SessionResponse> listMine(AppUserPrincipal principal, Pageable pageable) {
        Page<AssessmentSession> page =
                sessions.findByCandidateIdOrderByCreatedAtDesc(principal.id(), pageable);
        Instant now = Instant.now();
        return PageResponse.from(page, session -> toResponse(session, List.of(), now));
    }

    @Transactional(readOnly = true)
    public SessionResponse get(AppUserPrincipal principal, UUID sessionId) {
        return toResponse(requireOwned(principal, sessionId), List.of(), Instant.now());
    }

    /** Starts the clock. Idempotent so a double-click cannot shorten the run. */
    @Transactional
    public SessionResponse start(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        if (session.getStatus().isTerminal() || session.getStatus() == SessionStatus.SUBMITTED) {
            throw new ConflictException("This interview has already finished");
        }
        Instant now = Instant.now();
        session.start(now);
        session.getSections().stream()
                .filter(s -> s.getStatus() == SectionStatus.NOT_STARTED)
                .findFirst()
                .ifPresent(
                        s -> {
                            s.setStatus(SectionStatus.IN_PROGRESS);
                            s.setStartedAt(now);
                        });
        return toResponse(sessions.save(session), List.of(), now);
    }

    /** All served questions, candidate-safe, in order. */
    @Transactional(readOnly = true)
    public List<ServedQuestionResponse> questions(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        requireStarted(session);
        Map<UUID, CandidateAnswer> byQuestion = answersByQuestion(session.getId());
        List<ServedQuestionResponse> result = new ArrayList<>();
        for (AssessmentQuestion served : assessmentQuestions.findBySessionId(session.getId())) {
            result.add(served(served, byQuestion.get(served.getId())));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ServedQuestionResponse question(
            AppUserPrincipal principal, UUID sessionId, UUID assessmentQuestionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        requireStarted(session);
        AssessmentQuestion served = requireServed(session, assessmentQuestionId);
        return served(served, answers.findByAssessmentQuestionId(served.getId()).orElse(null));
    }

    /**
     * Builds the candidate-safe view, attaching the coding challenge id when
     * the question has one.
     *
     * <p>The lookup is per question rather than batched because only coding
     * questions trigger it, and an interview holds a handful of those at
     * most; a join on every served question would cost more than it saves.
     */
    private ServedQuestionResponse served(AssessmentQuestion question, CandidateAnswer answer) {
        UUID challengeId =
                question.getQuestion().getQuestionType().isCoding()
                        ? codingChallenges
                                .findByQuestionId(question.getQuestion().getId())
                                .map(challenge -> challenge.getId())
                                .orElse(null)
                        : null;
        return ServedQuestionResponse.from(question, answer, challengeId);
    }

    /** The next unanswered question, or empty when the candidate is done. */
    @Transactional(readOnly = true)
    public Optional<ServedQuestionResponse> next(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        requireStarted(session);
        Map<UUID, CandidateAnswer> byQuestion = answersByQuestion(session.getId());
        return assessmentQuestions.findBySessionId(session.getId()).stream()
                .filter(q -> q.getStatus() != AssessmentQuestionStatus.ANSWERED)
                .findFirst()
                .map(q -> served(q, byQuestion.get(q.getId())));
    }

    /**
     * Saves (or clears) one answer.
     *
     * <p>Upserts rather than appends so autosaving every few seconds cannot
     * grow the table without bound, and so resuming reads one row per
     * question.
     */
    @Transactional
    public ServedQuestionResponse saveAnswer(
            AppUserPrincipal principal,
            UUID sessionId,
            UUID assessmentQuestionId,
            SaveAnswerRequest request) {

        AssessmentSession session = requireOwned(principal, sessionId);
        requireOpen(session);
        AssessmentQuestion served = requireServed(session, assessmentQuestionId);

        CandidateAnswer answer =
                answers.findByAssessmentQuestionId(served.getId())
                        .orElseGet(() -> new CandidateAnswer(served));

        if (served.getQuestion().getQuestionType().isChoiceBased()) {
            answer.replaceSelectedOptions(resolveOptions(served.getQuestion(), request));
            answer.setAnswerText(null);
        } else {
            answer.setAnswerText(request.answerText());
            answer.replaceSelectedOptions(List.of());
        }
        answer.setBooleanAnswer(request.booleanAnswer());
        if (request.timeSpentSeconds() != null) {
            answer.setTimeSpentSeconds(request.timeSpentSeconds());
        }
        answer.setAnsweredAt(Instant.now());
        answers.save(answer);

        if (Boolean.TRUE.equals(request.flagged())) {
            served.setStatus(AssessmentQuestionStatus.FLAGGED);
        } else {
            served.setStatus(
                    answer.isAttempted()
                            ? AssessmentQuestionStatus.ANSWERED
                            : AssessmentQuestionStatus.PENDING);
        }
        assessmentQuestions.save(served);
        return served(served, answer);
    }

    private List<QuestionOption> resolveOptions(Question question, SaveAnswerRequest request) {
        if (request.selectedOptionIds() == null || request.selectedOptionIds().isEmpty()) {
            return List.of();
        }
        Set<UUID> wanted = new LinkedHashSet<>(request.selectedOptionIds());
        List<QuestionOption> resolved =
                question.getOptions().stream().filter(o -> wanted.contains(o.getId())).toList();
        if (resolved.size() != wanted.size()) {
            throw new ValidationException("An option id does not belong to this question");
        }
        if (question.getQuestionType().isSingleChoice() && resolved.size() > 1) {
            throw new ValidationException("This question accepts only one answer");
        }
        return resolved;
    }

    /** Marks a question skipped without recording an answer. */
    @Transactional
    public ServedQuestionResponse skip(
            AppUserPrincipal principal, UUID sessionId, UUID assessmentQuestionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        requireOpen(session);
        AssessmentQuestion served = requireServed(session, assessmentQuestionId);
        served.setStatus(AssessmentQuestionStatus.SKIPPED);
        assessmentQuestions.save(served);
        return served(served, answers.findByAssessmentQuestionId(served.getId()).orElse(null));
    }

    /** The review grid: what has been answered, flagged or left alone. */
    @Transactional(readOnly = true)
    public List<AnswerStateResponse> review(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        Map<UUID, CandidateAnswer> byQuestion = answersByQuestion(session.getId());
        List<AnswerStateResponse> states = new ArrayList<>();
        for (AssessmentQuestion served : assessmentQuestions.findBySessionId(session.getId())) {
            CandidateAnswer answer = byQuestion.get(served.getId());
            states.add(
                    new AnswerStateResponse(
                            served.getId(),
                            served.getDisplayOrder(),
                            served.getSection().getId(),
                            served.getStatus(),
                            answer != null && answer.isAttempted(),
                            answer == null ? 0 : answer.getTimeSpentSeconds()));
        }
        return states;
    }

    /** Ends the interview and scores everything that can be scored by machine. */
    @Transactional
    public SessionResponse submit(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        if (!session.getStatus().isOpenForAnswers()) {
            throw new ConflictException("This interview has already been submitted");
        }
        Instant now = Instant.now();
        session.setSubmittedAt(now);
        session.setStatus(SessionStatus.EVALUATING);
        session.getSections()
                .forEach(
                        s -> {
                            if (s.getStatus() != SectionStatus.SKIPPED) {
                                s.setStatus(SectionStatus.COMPLETED);
                                s.setCompletedAt(now);
                            }
                        });

        scoringService.scoreSession(session);

        session.setStatus(SessionStatus.COMPLETED);
        session.setCompletedAt(Instant.now());
        return toResponse(sessions.save(session), List.of(), now);
    }

    /** Abandons a run the candidate no longer wants. */
    @Transactional
    public SessionResponse abandon(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session = requireOwned(principal, sessionId);
        if (session.getStatus().isTerminal()) {
            return toResponse(session, List.of(), Instant.now());
        }
        session.setStatus(SessionStatus.ABANDONED);
        session.setCompletedAt(Instant.now());
        return toResponse(sessions.save(session), List.of(), Instant.now());
    }

    // --- helpers ----------------------------------------------------------

    private Map<UUID, CandidateAnswer> answersByQuestion(UUID sessionId) {
        return answers.findBySessionId(sessionId).stream()
                .collect(
                        java.util.stream.Collectors.toMap(
                                a -> a.getAssessmentQuestion().getId(), a -> a, (a, b) -> a));
    }

    /**
     * Loads a session the caller owns.
     *
     * <p>A session belonging to someone else is reported as missing, not as
     * forbidden, so session ids cannot be probed for existence.
     */
    private AssessmentSession requireOwned(AppUserPrincipal principal, UUID sessionId) {
        AssessmentSession session =
                sessions.findDetailById(sessionId)
                        .orElseThrow(() -> new NotFoundException("Interview not found"));
        if (!session.isOwnedBy(principal.id())) {
            throw new NotFoundException("Interview not found");
        }
        return session;
    }

    private AssessmentQuestion requireServed(AssessmentSession session, UUID assessmentQuestionId) {
        AssessmentQuestion served =
                assessmentQuestions
                        .findDetailById(assessmentQuestionId)
                        .orElseThrow(() -> new NotFoundException("Question not found"));
        if (!served.getSession().getId().equals(session.getId())) {
            throw new NotFoundException("Question not found");
        }
        return served;
    }

    private void requireStarted(AssessmentSession session) {
        if (session.getStartedAt() == null) {
            throw new ConflictException("Start the interview before requesting questions");
        }
        expireIfDue(session);
    }

    private void requireOpen(AssessmentSession session) {
        requireStarted(session);
        if (!session.getStatus().isOpenForAnswers()) {
            throw new ConflictException("This interview is no longer accepting answers");
        }
    }

    /**
     * Closes a run whose clock has run out.
     *
     * <p>Checked on access rather than by a scheduler so an unattended server
     * cannot leave a stale session answerable, and so no background job is
     * needed for correctness.
     */
    private void expireIfDue(AssessmentSession session) {
        if (session.getStatus().isOpenForAnswers() && session.isExpired(Instant.now())) {
            session.setStatus(SessionStatus.EXPIRED);
            session.setCompletedAt(Instant.now());
            scoringService.scoreSession(session);
            sessions.save(session);
            throw new ConflictException("The time allowed for this interview has elapsed");
        }
    }

    private SessionResponse toResponse(
            AssessmentSession session, List<String> warnings, Instant now) {
        List<SessionSectionResponse> sectionResponses = new ArrayList<>();
        for (AssessmentSessionSection section : session.getSections()) {
            long count =
                    session.getQuestions().stream()
                            .filter(q -> q.getSection().getId().equals(section.getId()))
                            .count();
            sectionResponses.add(SessionSectionResponse.from(section, (int) count));
        }
        return SessionResponse.from(session, sectionResponses, warnings, now);
    }

    /** Exposed for the adaptive path and tests. */
    DifficultyPreference preferenceOf(AssessmentSession session) {
        return session.getDifficultyPreference();
    }

    /** Exposed for tests: whether the session is a practice run. */
    boolean isPractice(AssessmentSession session) {
        return session.getMode() == SessionMode.PRACTICE;
    }
}
