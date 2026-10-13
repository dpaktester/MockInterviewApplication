package com.nextroundprep.coding.dto;

import java.util.List;
import java.util.UUID;

/**
 * The candidate's view of a coding challenge.
 *
 * <p>Structurally incapable of carrying answer key: there is no field for the
 * expected approach, the evaluation rules, a reference solution, or a hidden
 * test case. Hidden cases are represented only by {@link #hiddenTestCount}.
 */
public record ChallengeResponse(
        UUID id,
        UUID questionId,
        String problemStatement,
        String constraintsText,
        String inputSpec,
        String outputSpec,
        String sampleIoJson,
        String challengeKind,
        int timeLimitMs,
        int memoryLimitMb,
        List<LanguageOption> languages,
        List<PublicTestCase> publicTestCases,
        long hiddenTestCount,
        boolean executionAvailable,
        String executionUnavailableReason) {

    /** One entry in the IDE language dropdown. */
    public record LanguageOption(
            String language, String displayName, String fileExtension, String starterCode) {}

    /** A sample case the candidate is allowed to see in full. */
    public record PublicTestCase(UUID id, String name, String stdin, String expectedOutput) {}
}
