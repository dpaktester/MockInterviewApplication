package com.nextroundprep.coding.service;

import com.nextroundprep.assessment.entity.AssessmentQuestion;
import com.nextroundprep.assessment.repository.AssessmentQuestionRepository;
import com.nextroundprep.coding.dto.ChallengeResponse;
import com.nextroundprep.coding.dto.CodeRunRequest;
import com.nextroundprep.coding.dto.SubmissionResponse;
import com.nextroundprep.coding.entity.CodeExecutionResult;
import com.nextroundprep.coding.entity.CodeLanguage;
import com.nextroundprep.coding.entity.CodeSubmission;
import com.nextroundprep.coding.entity.CodingChallenge;
import com.nextroundprep.coding.entity.CodingChallengeLanguage;
import com.nextroundprep.coding.entity.CodingTestCase;
import com.nextroundprep.coding.entity.ExecutionStatus;
import com.nextroundprep.coding.entity.SubmissionKind;
import com.nextroundprep.coding.entity.SubmissionStatus;
import com.nextroundprep.coding.entity.TestCaseVisibility;
import com.nextroundprep.coding.repository.CodeSubmissionRepository;
import com.nextroundprep.coding.repository.CodingChallengeRepository;
import com.nextroundprep.coding.repository.CodingTestCaseRepository;
import com.nextroundprep.coding.runner.CodeRunner;
import com.nextroundprep.coding.runner.ExecutionOutcome;
import com.nextroundprep.coding.runner.ExecutionRequest;
import com.nextroundprep.common.dto.PageResponse;
import com.nextroundprep.common.exception.NotFoundException;
import com.nextroundprep.common.exception.PayloadTooLargeException;
import com.nextroundprep.common.exception.RunnerNotConfiguredException;
import com.nextroundprep.common.exception.ValidationException;
import com.nextroundprep.config.RunnerProperties;
import com.nextroundprep.security.AppUserPrincipal;
import com.nextroundprep.user.entity.User;
import com.nextroundprep.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs and grades candidate code.
 *
 * <p>Three rules shape this class:
 *
 * <ol>
 *   <li>Candidate code is never executed in this JVM. Everything goes through
 *       {@link CodeRunner}, and an unconfigured runner refuses rather than
 *       falling back.
 *   <li>A Run executes PUBLIC test cases only and never scores. A Submit
 *       executes every case and produces the score from the weighted pass
 *       rate, which is how partial credit is awarded.
 *   <li>Hidden test cases never reach the candidate projection. The
 *       repository filters them in SQL for the Run path, and
 *       {@link #toResponse} drops hidden results for the Submit path while
 *       still reporting the aggregate counts.
 * </ol>
 */
@Service
public class CodeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CodeExecutionService.class);

    /** How long a request waits for a concurrency slot before giving up. */
    private static final long QUEUE_WAIT_SECONDS = 30;

    /** Truncation ceiling for any single captured stream. */
    private static final int MAX_CAPTURED_OUTPUT = 20_000;

    private final CodingChallengeRepository challenges;
    private final CodingTestCaseRepository testCases;
    private final CodeSubmissionRepository submissions;
    private final AssessmentQuestionRepository assessmentQuestions;
    private final UserRepository users;
    private final CodeRunner runner;
    private final OutputComparator comparator;
    private final RunnerProperties properties;

    /** Backend-side gate so a burst of submissions cannot overwhelm the runner. */
    private final Semaphore concurrencyGate;

    public CodeExecutionService(
            CodingChallengeRepository challenges,
            CodingTestCaseRepository testCases,
            CodeSubmissionRepository submissions,
            AssessmentQuestionRepository assessmentQuestions,
            UserRepository users,
            CodeRunner runner,
            OutputComparator comparator,
            RunnerProperties properties) {
        this.challenges = challenges;
        this.testCases = testCases;
        this.submissions = submissions;
        this.assessmentQuestions = assessmentQuestions;
        this.users = users;
        this.runner = runner;
        this.comparator = comparator;
        this.properties = properties;
        this.concurrencyGate = new Semaphore(Math.max(1, properties.getMaxConcurrent()), true);
    }

    // ---------------------------------------------------------------- reads

    /** The candidate-facing challenge view, including only PUBLIC test cases. */
    @Transactional(readOnly = true)
    public ChallengeResponse getChallenge(UUID challengeId) {
        CodingChallenge challenge =
                challenges
                        .findDetailById(challengeId)
                        .orElseThrow(() -> NotFoundException.of("Coding challenge"));
        List<ChallengeResponse.PublicTestCase> samples =
                testCases.findPublicByChallengeId(challengeId).stream()
                        .map(
                                t ->
                                        new ChallengeResponse.PublicTestCase(
                                                t.getId(),
                                                t.getName(),
                                                t.getStdin(),
                                                t.getExpectedOutput()))
                        .toList();
        long hidden =
                testCases.countByChallengeIdAndVisibility(challengeId, TestCaseVisibility.HIDDEN);
        Set<CodeLanguage> runnable = runnableLanguages();
        List<ChallengeResponse.LanguageOption> languages =
                challenge.getLanguages().stream()
                        .filter(CodingChallengeLanguage::isEnabled)
                        .filter(l -> runnable.isEmpty() || runnable.contains(l.getLanguage()))
                        .map(
                                l ->
                                        new ChallengeResponse.LanguageOption(
                                                l.getLanguage().name(),
                                                l.getLanguage().displayName(),
                                                l.getLanguage().fileExtension(),
                                                l.getStarterCode()))
                        .toList();
        boolean available = runner.isAvailable();
        return new ChallengeResponse(
                challenge.getId(),
                challenge.getQuestion().getId(),
                challenge.getProblemStatement(),
                challenge.getConstraintsText(),
                challenge.getInputSpec(),
                challenge.getOutputSpec(),
                challenge.getSampleIoJson(),
                challenge.getChallengeKind().name(),
                challenge.getTimeLimitMs(),
                challenge.getMemoryLimitMb(),
                languages,
                samples,
                hidden,
                available,
                available
                        ? null
                        : "Code execution is not configured on this environment; "
                                + "you can still write and save your solution.");
    }

    /** One submission, provided it belongs to the caller. */
    @Transactional(readOnly = true)
    public SubmissionResponse getSubmission(AppUserPrincipal principal, UUID submissionId) {
        CodeSubmission submission =
                submissions
                        .findDetailById(submissionId)
                        .orElseThrow(() -> NotFoundException.of("Submission"));
        if (!submission.getCandidate().getId().equals(principal.id()) && !principal.isAdmin()) {
            // 404 rather than 403, so ids cannot be probed.
            throw NotFoundException.of("Submission");
        }
        return toResponse(submission);
    }

    /** Submission history for the caller on one challenge, newest first. */
    @Transactional(readOnly = true)
    public PageResponse<SubmissionResponse> history(
            AppUserPrincipal principal, UUID challengeId, Pageable pageable) {
        Page<CodeSubmission> page = submissions.history(principal.id(), challengeId, pageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    // ------------------------------------------------------------ execution

    /** Executes against PUBLIC test cases only. Never scores. */
    @Transactional
    public SubmissionResponse run(
            AppUserPrincipal principal, UUID challengeId, CodeRunRequest request) {
        return execute(principal, challengeId, request, SubmissionKind.RUN);
    }

    /** Executes against every test case and scores the attempt. */
    @Transactional
    public SubmissionResponse submit(
            AppUserPrincipal principal, UUID challengeId, CodeRunRequest request) {
        return execute(principal, challengeId, request, SubmissionKind.SUBMIT);
    }

    private SubmissionResponse execute(
            AppUserPrincipal principal,
            UUID challengeId,
            CodeRunRequest request,
            SubmissionKind kind) {
        CodingChallenge challenge =
                challenges
                        .findDetailById(challengeId)
                        .orElseThrow(() -> NotFoundException.of("Coding challenge"));
        CodeLanguage language = resolveLanguage(challenge, request.language());
        enforceSourceLimit(request.sourceCode());
        if (!runner.isAvailable()) {
            // Nothing was dispatched, so there is no attempt worth recording.
            throw new RunnerNotConfiguredException(
                    "Code execution is not configured on this environment");
        }

        User candidate =
                users.findById(principal.id())
                        .orElseThrow(() -> NotFoundException.of("User"));
        CodeSubmission submission =
                new CodeSubmission(candidate, challenge, language, request.sourceCode(), kind);
        submission.setStdin(request.stdin());
        submission.setRunnerProvider(runner.providerName());
        linkToAssessment(principal, submission, request.assessmentQuestionId());

        List<CodingTestCase> cases =
                kind.includesHiddenTests()
                        ? testCases.findAllByChallengeId(challengeId)
                        : testCases.findPublicByChallengeId(challengeId);
        if (cases.isEmpty()) {
            // An ad-hoc run with no sample cases: execute once against the
            // candidate's own stdin so the IDE still shows output.
            runFreeform(submission, challenge, language, request.stdin());
        } else {
            runAgainstCases(submission, challenge, language, cases);
        }
        submissions.save(submission);
        return toResponse(submission);
    }

    /** Executes each case in order, stopping early on a compile error. */
    private void runAgainstCases(
            CodeSubmission submission,
            CodingChallenge challenge,
            CodeLanguage language,
            List<CodingTestCase> cases) {
        boolean compileFailed = false;
        for (CodingTestCase testCase : cases) {
            if (compileFailed) {
                submission.addResult(
                        new CodeExecutionResult(
                                submission, testCase, ExecutionStatus.SKIPPED, false));
                continue;
            }
            ExecutionOutcome outcome =
                    dispatch(
                            new ExecutionRequest(
                                    language,
                                    submission.getSourceCode(),
                                    testCase.getStdin(),
                                    cpuLimitSeconds(challenge),
                                    properties.getWallTimeLimitSeconds(),
                                    challenge.getMemoryLimitMb(),
                                    properties.isEnableNetwork()));
            if (outcome.status() == ExecutionStatus.COMPILE_ERROR) {
                compileFailed = true;
                submission.setCompileOutput(truncate(outcome.compileOutput()));
            }
            boolean passed =
                    outcome.ran()
                            && comparator.matches(
                                    testCase.getExpectedOutput(),
                                    outcome.stdout(),
                                    testCase.getComparisonMode());
            ExecutionStatus status =
                    outcome.ran()
                            ? (passed ? ExecutionStatus.PASSED : ExecutionStatus.FAILED)
                            : outcome.status();
            CodeExecutionResult result =
                    new CodeExecutionResult(submission, testCase, status, passed);
            result.setStdout(truncate(outcome.stdout()));
            result.setStderr(truncate(outcome.stderr()));
            result.setExitCode(outcome.exitCode());
            result.setExecutionTimeMs(outcome.executionTimeMs());
            result.setMemoryKb(outcome.memoryKb());
            submission.addResult(result);
        }
        finish(submission, compileFailed);
    }

    /** One execution against the candidate's own stdin, with no grading. */
    private void runFreeform(
            CodeSubmission submission,
            CodingChallenge challenge,
            CodeLanguage language,
            String stdin) {
        ExecutionOutcome outcome =
                dispatch(
                        new ExecutionRequest(
                                language,
                                submission.getSourceCode(),
                                stdin,
                                cpuLimitSeconds(challenge),
                                properties.getWallTimeLimitSeconds(),
                                challenge.getMemoryLimitMb(),
                                properties.isEnableNetwork()));
        submission.setCompileOutput(truncate(outcome.compileOutput()));
        submission.setStatus(mapTerminalStatus(outcome.status()));
        submission.setStatusDetail(outcome.detail());
        submission.setCompletedAt(Instant.now());
    }

    /**
     * Acquires a concurrency slot and calls the runner. Never throws: a
     * failure becomes an {@link ExecutionStatus#INTERNAL_ERROR} outcome so the
     * submission record stays complete.
     */
    private ExecutionOutcome dispatch(ExecutionRequest request) {
        boolean acquired = false;
        try {
            acquired = concurrencyGate.tryAcquire(QUEUE_WAIT_SECONDS, TimeUnit.SECONDS);
            if (!acquired) {
                return ExecutionOutcome.of(
                        ExecutionStatus.INTERNAL_ERROR,
                        "The code runner is busy; please try again in a moment");
            }
            return runner.execute(request);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return ExecutionOutcome.of(
                    ExecutionStatus.INTERNAL_ERROR, "Execution was interrupted");
        } catch (RuntimeException ex) {
            log.warn("Code runner dispatch failed: {}", ex.getClass().getSimpleName());
            return ExecutionOutcome.of(
                    ExecutionStatus.INTERNAL_ERROR, "The code runner is unavailable");
        } finally {
            if (acquired) {
                concurrencyGate.release();
            }
        }
    }

    /** Derives the overall status and the score from the per-case results. */
    private void finish(CodeSubmission submission, boolean compileFailed) {
        BigDecimal questionMax =
                submission.getAssessmentQuestion() == null
                        ? null
                        : submission.getAssessmentQuestion().getMaxScore();
        submission.summarise(questionMax);
        if (compileFailed) {
            submission.setStatus(SubmissionStatus.COMPILE_ERROR);
            submission.setStatusDetail("The submission did not compile");
        } else if (submission.getResults().stream()
                .anyMatch(r -> r.getStatus() == ExecutionStatus.INTERNAL_ERROR)) {
            submission.setStatus(SubmissionStatus.RUNNER_UNAVAILABLE);
            submission.setStatusDetail("One or more test cases could not be executed");
        } else {
            submission.setStatus(SubmissionStatus.COMPLETED);
        }
        submission.setCompletedAt(Instant.now());
    }

    private SubmissionStatus mapTerminalStatus(ExecutionStatus status) {
        return switch (status) {
            case PASSED, FAILED -> SubmissionStatus.COMPLETED;
            case COMPILE_ERROR -> SubmissionStatus.COMPILE_ERROR;
            case RUNTIME_ERROR -> SubmissionStatus.RUNTIME_ERROR;
            case TIME_LIMIT_EXCEEDED -> SubmissionStatus.TIME_LIMIT_EXCEEDED;
            case MEMORY_LIMIT_EXCEEDED -> SubmissionStatus.MEMORY_LIMIT_EXCEEDED;
            case INTERNAL_ERROR, SKIPPED -> SubmissionStatus.RUNNER_UNAVAILABLE;
        };
    }

    // ---------------------------------------------------------- validation

    /**
     * A language must be enabled on the challenge, present in the deployment
     * allowlist, and supported by the active runner. All three are checked
     * server side; the dropdown is a convenience, not the control.
     */
    private CodeLanguage resolveLanguage(CodingChallenge challenge, String raw) {
        CodeLanguage language =
                CodeLanguage.parse(raw)
                        .orElseThrow(
                                () ->
                                        ValidationException.field(
                                                "language", "is not a supported language"));
        if (!challenge.supports(language)) {
            throw ValidationException.field(
                    "language", "is not enabled for this challenge");
        }
        if (!allowlist().contains(language)) {
            throw ValidationException.field(
                    "language", "is not permitted on this environment");
        }
        Set<CodeLanguage> runnable = runner.supportedLanguages();
        if (!runnable.isEmpty() && !runnable.contains(language)) {
            throw ValidationException.field(
                    "language", "cannot be executed by the configured runner");
        }
        return language;
    }

    private void enforceSourceLimit(String sourceCode) {
        if (sourceCode != null && sourceCode.length() > properties.getMaxSourceLength()) {
            throw new PayloadTooLargeException(
                    "Source code exceeds the "
                            + properties.getMaxSourceLength()
                            + " character limit");
        }
    }

    /** The configured allowlist, parsed once per call and fail-closed on typos. */
    private Set<CodeLanguage> allowlist() {
        Set<CodeLanguage> allowed = EnumSet.noneOf(CodeLanguage.class);
        for (String raw : properties.getAllowedLanguages()) {
            CodeLanguage.parse(raw).ifPresent(allowed::add);
        }
        return allowed;
    }

    /** Intersection of the allowlist and what the runner can actually execute. */
    private Set<CodeLanguage> runnableLanguages() {
        Set<CodeLanguage> allowed = allowlist();
        Set<CodeLanguage> supported = runner.supportedLanguages();
        if (supported.isEmpty()) {
            return allowed;
        }
        Set<CodeLanguage> intersection = EnumSet.copyOf(allowed);
        intersection.retainAll(supported);
        return intersection;
    }

    /**
     * Attaches the submission to a served question, after confirming the
     * question belongs to the caller. Without this check a candidate could
     * post a score onto another candidate's session.
     */
    private void linkToAssessment(
            AppUserPrincipal principal, CodeSubmission submission, UUID assessmentQuestionId) {
        if (assessmentQuestionId == null) {
            return;
        }
        AssessmentQuestion assessmentQuestion =
                assessmentQuestions
                        .findDetailById(assessmentQuestionId)
                        .orElseThrow(() -> NotFoundException.of("Assessment question"));
        if (!assessmentQuestion.getSession().isOwnedBy(principal.id())) {
            throw NotFoundException.of("Assessment question");
        }
        submission.setAssessmentQuestion(assessmentQuestion);
        submission.setSession(assessmentQuestion.getSession());
    }

    /** Caps the challenge's own limit by the deployment ceiling, never above it. */
    private int cpuLimitSeconds(CodingChallenge challenge) {
        int fromChallenge = Math.max(1, (int) Math.ceil(challenge.getTimeLimitMs() / 1000.0));
        return Math.min(fromChallenge, properties.getCpuTimeLimitSeconds());
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_CAPTURED_OUTPUT
                ? value
                : value.substring(0, MAX_CAPTURED_OUTPUT) + "\n… output truncated";
    }

    // ------------------------------------------------------------- mapping

    /**
     * Builds the candidate projection. Hidden results are reduced to counts
     * here; the DTO has no field that could carry their content.
     */
    private SubmissionResponse toResponse(CodeSubmission submission) {
        List<SubmissionResponse.ExecutionResultResponse> visible = new ArrayList<>();
        long hiddenCount = 0;
        long hiddenPassed = 0;
        for (CodeExecutionResult result : submission.getResults()) {
            if (result.isHidden()) {
                hiddenCount++;
                if (result.isPassed()) {
                    hiddenPassed++;
                }
                continue;
            }
            visible.add(
                    new SubmissionResponse.ExecutionResultResponse(
                            result.getTestCaseName(),
                            result.getStatus().name(),
                            result.isPassed(),
                            result.getStdout(),
                            result.getStderr(),
                            result.getExitCode(),
                            result.getExecutionTimeMs(),
                            result.getMemoryKb()));
        }
        return new SubmissionResponse(
                submission.getId(),
                submission.getChallenge().getId(),
                submission.getKind().name(),
                submission.getLanguage().name(),
                submission.getStatus().name(),
                submission.getStatusDetail(),
                submission.getCompileOutput(),
                submission.getTotalTests(),
                submission.getPassedTests(),
                hiddenCount,
                hiddenPassed,
                submission.getScore(),
                submission.getMaxScore(),
                submission.getTotalTimeMs(),
                submission.getMaxMemoryKb(),
                submission.getCreatedAt(),
                submission.getCompletedAt(),
                visible);
    }
}
