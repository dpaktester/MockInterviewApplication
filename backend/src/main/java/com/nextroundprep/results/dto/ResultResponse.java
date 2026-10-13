package com.nextroundprep.results.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The full results dashboard for one interview (spec 11).
 *
 * <p>{@code disclaimer} is a field rather than UI copy on purpose: every
 * channel that renders a result — web, PDF, CSV — then carries the same
 * statement that this is practice performance and not a hiring prediction.
 */
public record ResultResponse(
        UUID resultId,
        UUID sessionId,
        String sessionTitle,
        String sessionStatus,
        BigDecimal overallScore,
        BigDecimal overallPercentage,
        String readinessLevel,
        String readinessLabel,
        String readinessGuidance,
        SectionScoreView objective,
        SectionScoreView coding,
        SectionScoreView behavioral,
        BigDecimal codingTestPassRate,
        List<String> codeQualityFeedback,
        int totalTimeSeconds,
        int questionsAttempted,
        int questionsTotal,
        List<SkillScoreView> skillScores,
        List<BucketScoreView> topicScores,
        List<BucketScoreView> difficultyScores,
        List<String> strengths,
        List<String> improvementAreas,
        List<String> recommendedTopics,
        List<PracticeSuggestionView> suggestedPractice,
        List<CalculationStepView> calculation,
        boolean requiresHumanReview,
        Instant computedAt,
        String disclaimer) {

    public static final String DISCLAIMER =
            "This is a practice assessment result. It measures performance on the "
                    + "questions attempted here and is not a validated prediction of hiring "
                    + "outcomes or job performance.";
}
